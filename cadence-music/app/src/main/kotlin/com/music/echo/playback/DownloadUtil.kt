package echo.music.iad1tya.playback

import android.content.Context
import android.net.ConnectivityManager
import androidx.core.content.getSystemService
import androidx.media3.database.DatabaseProvider
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.scheduler.Requirements
import com.music.innertube.YouTube
import com.music.innertube.models.IpVersion
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.constants.DownloadOnWifiOnlyKey
import echo.music.iad1tya.constants.DownloadQuality
import echo.music.iad1tya.constants.DownloadQualityKey
import echo.music.iad1tya.constants.DownloadWithMetadataKey
import echo.music.iad1tya.constants.IpVersionKey
import echo.music.iad1tya.constants.JioSaavnSourceEnabledKey
import echo.music.iad1tya.data.sources.TrackSourceOverrideMode
import echo.music.iad1tya.data.sources.TrackSourceOverrideStore
import echo.music.iad1tya.data.sources.extra.ExtraAudioSources
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.db.entities.FormatEntity
import echo.music.iad1tya.db.entities.LyricsEntity
import echo.music.iad1tya.db.entities.PinnedDownloadEntity
import echo.music.iad1tya.db.entities.SongArtistMap
import echo.music.iad1tya.db.entities.SongEntity
import echo.music.iad1tya.di.AppModule
import echo.music.iad1tya.di.DownloadCache
import echo.music.iad1tya.di.PlayerCache
import echo.music.iad1tya.lyrics.LyricsProviderRegistry
import echo.music.iad1tya.lyrics.LyricsUtils
import echo.music.iad1tya.ui.utils.resize
import echo.music.iad1tya.utils.OfflineModeController
import echo.music.iad1tya.utils.YTPlayerUtils
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.enumPreference
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Dns
import okhttp3.OkHttpClient
import org.json.JSONObject

data class DownloadTrackPayload(
  val title: String,
  val artist: String = "",
  val durationSec: Int = -1,
  val thumbnailUrl: String? = null,
  val albumName: String? = null,
  val explicit: Boolean = false,
  val isAuto: Boolean = false,
)

enum class CollectionDownloadStatus {
  IDLE,
  PREPARING,
  DOWNLOADING,
  PAUSED,
  PARTIAL_OR_FAILED,
  COMPLETED,
}

data class CollectionDownloadAggregate(
  val status: CollectionDownloadStatus = CollectionDownloadStatus.IDLE,
  val completedCount: Int = 0,
  val queuedCount: Int = 0,
  val failedCount: Int = 0,
  val unavailableCount: Int = 0,
  val remainingCount: Int = 0,
  val matchedCount: Int = 0,
  val totalCount: Int = 0,
  val hasActiveJob: Boolean = false,
  val isPreparing: Boolean = false,
  val progressFraction: Float = 0f,
)

@Singleton
class DownloadUtil
@Inject
constructor(
  @ApplicationContext private val context: Context,
  val database: MusicDatabase,
  val databaseProvider: DatabaseProvider,
  @DownloadCache val downloadCache: SimpleCache,
  @PlayerCache val playerCache: SimpleCache,
) {
  private val connectivityManager = context.getSystemService<ConnectivityManager>()!!
  private val downloadQuality by
    enumPreference(context, DownloadQualityKey, DownloadQuality.HIGH)
  private val ipVersion by enumPreference(context, IpVersionKey, IpVersion.AUTO)
  private val songUrlCache = ConcurrentHashMap<String, ResolvedStream>()

  /** Drops any cached download URL for [mediaId] (called when user switches track source). */
  fun invalidateCachedUrl(mediaId: String) {
    songUrlCache.keys.removeIf { it.startsWith("${mediaId}_") }
  }

  @Volatile private var jioSaavnEnabledSnapshot = true
  @Volatile private var downloadWithMetadataSnapshot = true

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  val downloads = MutableStateFlow<Map<String, Download>>(emptyMap())

  /** Live set of pinned `mediaId`s mirrored from Room (`pinned_download`) for `< 1 ms` checks. */
  private val _pinnedIds = MutableStateFlow<Set<String>>(emptySet())
  val pinnedIds = _pinnedIds.asStateFlow()

  fun clearSongUrlCache() {
    songUrlCache.clear()
  }

  private val isUnifiedCache: Boolean = downloadCache === playerCache

  private val headProbeClient: OkHttpClient by lazy {
    echo.music.iad1tya.net.CadenceHttpClient.downloads.newBuilder()
      .connectTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
      .readTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
      .callTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
      .build()
  }

  private val okHttpUpstream: androidx.media3.datasource.DataSource.Factory by lazy {
    com.music.echo.playback.ChunkedDataSource.Factory(
      OkHttpDataSource.Factory(
        echo.music.iad1tya.net.CadenceHttpClient.downloads,
      ),
      1024L * 1024L,
    )
  }

  private val resolvingDataSourceFactory: androidx.media3.datasource.DataSource.Factory =
    ResolvingDataSource.Factory(
      if (isUnifiedCache) {
        // Unified media_store: DownloadManager already wraps this upstream in CacheDataSource.
        okHttpUpstream
      } else {
        CacheDataSource.Factory()
          .setCache(playerCache)
          .setUpstreamDataSourceFactory(okHttpUpstream)
          .setCacheWriteDataSinkFactory(null)
          .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
      },
    ) { dataSpec ->
      // Canvas passthrough — never match audio JioSaavn `.mp4` URLs here.
      val rawUri = dataSpec.uri.toString()
      val uriPath = rawUri.substringBefore('?')
      if (
        dataSpec.key?.endsWith("_canvas") == true ||
          rawUri.contains("apple.com") ||
          rawUri.contains("music.apple") ||
          uriPath.endsWith(".m3u8", ignoreCase = true)
      ) {
        return@Factory dataSpec
      }

      val mediaId = dataSpec.key ?: error("No media id")

      songUrlCache["${mediaId}_${downloadQuality.name}"]
        ?.takeIf { it.expiresAtMs > System.currentTimeMillis() }
        ?.let { return@Factory it.resolve(dataSpec) }

      val existingSongInfo = runCatching { database.getSongByIdBlocking(mediaId) }.getOrNull()
      val existing = existingSongInfo?.song

      val effectiveAudioQuality =
        when (downloadQuality) {
          DownloadQuality.DATA_SAVER -> AudioQuality.LOW
          DownloadQuality.STANDARD -> AudioQuality.AUTO
          DownloadQuality.HIGH,
          DownloadQuality.YOUTUBE -> AudioQuality.AUTO
        }

      val override = TrackSourceOverrideStore.get(mediaId)
      val jioSaavnEnabled = jioSaavnEnabledSnapshot
      val canTrySaavn =
        jioSaavnEnabled &&
          downloadQuality != DownloadQuality.DATA_SAVER &&
          downloadQuality != DownloadQuality.YOUTUBE &&
          override?.mode != TrackSourceOverrideMode.FORCE_YOUTUBE

      // Smart source parity: respect TrackSourceOverrideStore + strict ±5s JioSaavn AAC 320 kbps
      var resolvedSaavnUrl: String? = null
      var resolvedSaavnBitrate = 0
      var resolvedSaavnCodec = "mp4a.40.2"
      if (canTrySaavn && existing != null && !existing.title.equals("Unknown", true)) {
        val artistStr = existingSongInfo.artists.joinToString(", ") { it.name }
        val durationMs = existing.duration.takeIf { it > 0 }?.times(1000L)
        val saavn =
          runBlocking(Dispatchers.IO) {
            kotlinx.coroutines.withTimeoutOrNull(RESOLVE_STREAM_DEADLINE_MS) {
              echo.music.iad1tya.utils.runSuspendCatching {
                ExtraAudioSources.resolveStream(
                  title = existing.title,
                  artist = artistStr,
                  durationMs = durationMs,
                  enableJioSaavn = true,
                  pinnedSaavnId =
                    if (override?.mode == TrackSourceOverrideMode.PIN_JIOSAAVN) {
                      override.pinnedProviderId
                    } else null,
                )
              }.getOrNull()
            }
          }
        // Enforce 320 kbps parity with MusicService unless user explicitly pinned a JioSaavn ID.
        val isPinnedSaavn = override?.mode == TrackSourceOverrideMode.PIN_JIOSAAVN
        if (saavn != null && saavn.url.isNotBlank() && (isPinnedSaavn || saavn.qualityLabel.contains("320"))) {
          resolvedSaavnUrl = saavn.url
          resolvedSaavnCodec = saavn.codec
          resolvedSaavnBitrate = if (saavn.qualityLabel.contains("320")) 320_000 else 160_000
        }
      }

      if (resolvedSaavnUrl != null) {
        val probedLength =
          runCatching {
            val req = okhttp3.Request.Builder().url(resolvedSaavnUrl).head().build()
            headProbeClient.newCall(req).execute().use { resp ->
              resp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L } ?: 0L
            }
          }.getOrDefault(0L)
        val requiredBytes = probedLength + (64L * 1024L * 1024L)
        val availableBytes =
          runCatching { android.os.StatFs(context.filesDir.path).availableBytes }
            .getOrDefault(Long.MAX_VALUE)
        if (availableBytes < requiredBytes) {
          throw java.io.IOException("Insufficient storage space for download")
        }
        val existingFormat = existingSongInfo?.format
        database.query {
          upsert(
            FormatEntity(
              id = mediaId,
              itag = 0,
              mimeType = "audio/mp4",
              codecs = resolvedSaavnCodec,
              bitrate = resolvedSaavnBitrate,
              sampleRate = 48000,
              contentLength = probedLength,
              loudnessDb =
                StreamReliabilityPolicy.resolveMergedLoudness(
                  isFromAddonFallback = true,
                  incomingLoudnessDb = null,
                  existingLoudnessDb = existingFormat?.loudnessDb,
                ),
              perceptualLoudnessDb =
                StreamReliabilityPolicy.resolveMergedLoudness(
                  isFromAddonFallback = true,
                  incomingLoudnessDb = null,
                  existingLoudnessDb = existingFormat?.perceptualLoudnessDb,
                ),
              playbackUrl =
                StreamReliabilityPolicy.resolveMergedPlaybackUrl(
                  incomingPlaybackUrl = null,
                  existingPlaybackUrl = existingFormat?.playbackUrl,
                ),
            ),
          )
        }
        existing?.thumbnailUrl?.let { url ->
          scope.launch { OfflineArtworkStore.pin(context, "song:$mediaId", url) }
        }
        if (downloadWithMetadataSnapshot && existing != null) {
          scope.launch(Dispatchers.IO) {
            cacheLyricsForDownload(
              mediaId = mediaId,
              title = existing.title,
              artist = existingSongInfo.artists.joinToString { it.name },
              duration = existing.duration.takeIf { it > 0 } ?: 0,
            )
          }
        }
        val stream =
          ResolvedStream(
            url = resolvedSaavnUrl,
            expiresAtMs = System.currentTimeMillis() + 45L * 60_000L,
            headers = emptyMap(),
            isFromExtension = true,
          )
        songUrlCache["${mediaId}_${downloadQuality.name}"] = stream
        return@Factory stream.resolve(dataSpec)
      }

      val playbackData =
        runBlocking(Dispatchers.IO) {
            kotlinx.coroutines.withTimeoutOrNull(RESOLVE_STREAM_DEADLINE_MS) {
              YTPlayerUtils.playerResponseForPlayback(
                videoId = mediaId,
                audioQuality = effectiveAudioQuality,
                connectivityManager = connectivityManager,
              )
            } ?: Result.failure(java.io.IOException("Download stream resolution timed out"))
          }
          .getOrThrow()
      val format = playbackData.format

      val requiredBytes = (format.contentLength ?: 0L) + 64L * 1024L * 1024L
      val availableBytes =
        runCatching { android.os.StatFs(context.filesDir.path).availableBytes }
          .getOrDefault(Long.MAX_VALUE)
      if (format.contentLength != null && availableBytes < requiredBytes) {
        throw java.io.IOException("Insufficient storage space for download")
      }

      val downloadMetadata = downloadWithMetadataSnapshot

      // Resolve missing videoDetails if InnerTubeX fallback omitted metadata — NEVER save "Unknown"!
      val resolvedDetails =
        playbackData.videoDetails
          ?: runBlocking(Dispatchers.IO) {
            kotlinx.coroutines.withTimeoutOrNull(METADATA_DEADLINE_MS) {
              YTPlayerUtils.playerResponseForMetadata(mediaId, null).getOrNull()?.videoDetails
            }
          }

      database.query {
        upsert(
          FormatEntity(
            id = mediaId,
            itag = format.itag,
            mimeType = format.mimeType.split(";")[0],
            codecs =
              format.mimeType.split("codecs=").getOrNull(1)?.removeSurrounding("\"") ?: "opus",
            bitrate = format.bitrate,
            sampleRate = format.audioSampleRate,
            contentLength = format.contentLength ?: 0L,
            loudnessDb = playbackData.audioConfig?.loudnessDb,
            perceptualLoudnessDb = playbackData.audioConfig?.perceptualLoudnessDb,
            playbackUrl = playbackData.playbackTracking?.videostatsPlaybackUrl?.baseUrl,
          ),
        )

        val fallbackTitle =
          existing?.title?.takeIf { it.isNotBlank() && !it.equals("Unknown", true) }
            ?: resolvedDetails?.title?.takeIf { it.isNotBlank() }
        val fallbackDuration =
          existing?.duration?.takeIf { it > 0 }
            ?: resolvedDetails?.lengthSeconds?.toIntOrNull()?.takeIf { it > 0 }
            ?: -1
        val fallbackThumb =
          existing?.thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: resolvedDetails?.thumbnail?.thumbnails?.lastOrNull()?.url?.resize(1200, 1200)

        if (existing != null) {
          val repaired =
            existing.copy(
              title = fallbackTitle ?: existing.title,
              duration = if (existing.duration <= 0 && fallbackDuration > 0) fallbackDuration else existing.duration,
              thumbnailUrl = fallbackThumb ?: existing.thumbnailUrl,
            )
          if (repaired != existing) update(repaired)
        } else if (fallbackTitle != null) {
          upsert(
            SongEntity(
              id = mediaId,
              title = fallbackTitle,
              duration = fallbackDuration,
              thumbnailUrl = fallbackThumb,
              dateDownload = null,
              isDownloaded = false,
            ),
          )
        }

        if (existingSongInfo?.artists.isNullOrEmpty()) {
          val author = resolvedDetails?.author?.takeIf { it.isNotBlank() }
          if (author != null) {
            val artistId =
              resolvedDetails.channelId?.takeIf { it.isNotBlank() }
                ?: "LA_${UUID.nameUUIDFromBytes(author.toByteArray())}"
            insert(ArtistEntity(id = artistId, name = author))
            insert(SongArtistMap(songId = mediaId, artistId = artistId, position = 0))
          }
        }

        fallbackThumb?.let { url ->
          scope.launch { OfflineArtworkStore.pin(context, "song:$mediaId", url) }
        }
      }

      if (downloadMetadata) {
        scope.launch(Dispatchers.IO) {
          try {
            val title =
              existingSongInfo?.title?.takeIf { !it.equals("Unknown", true) }
                ?: resolvedDetails?.title
                ?: return@launch
            val artist =
              existingSongInfo?.artists?.joinToString { it.name }
                ?: resolvedDetails?.author
                ?: ""
            val duration =
              existing?.duration?.takeIf { it > 0 }
                ?: resolvedDetails?.lengthSeconds?.toIntOrNull()
                ?: 0

            val providers =
              LyricsProviderRegistry.getDefaultProviderOrder().mapNotNull {
                LyricsProviderRegistry.getProviderByName(it)
              }
            var foundLyrics: String? = null
            var foundProvider: String? = null
            for (provider in providers) {
              if (!provider.isEnabled(context)) continue
              val res = provider.getLyrics(mediaId, title, artist, duration, null).getOrNull()
              if (res != null && res != LyricsEntity.LYRICS_NOT_FOUND && res.isNotBlank()) {
                foundLyrics = res
                foundProvider = provider.name
                if (LyricsUtils.hasSyncedLyrics(res)) break
              }
            }
            if (foundLyrics != null && foundProvider != null) {
              database.query {
                upsert(LyricsEntity(id = mediaId, lyrics = foundLyrics, provider = foundProvider))
              }
            }
          } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
          } catch (e: Exception) {
            timber.log.Timber.tag("DownloadUtil").w(e, "Failed caching lyrics during download for $mediaId")
          }
        }
      }

      val stream = ResolvedStream.from(playbackData)
      songUrlCache["${mediaId}_${downloadQuality.name}"] = stream
      stream.resolve(dataSpec)
    }

  private val dataSourceFactory: androidx.media3.datasource.DataSource.Factory =
    androidx.media3.datasource.DataSource.Factory {
      val upstream = resolvingDataSourceFactory.createDataSource()
      object : androidx.media3.datasource.DataSource by upstream {
        private var mediaId: String? = null

        override fun open(dataSpec: androidx.media3.datasource.DataSpec): Long {
          mediaId = dataSpec.key
          return evictOnRefusal { upstream.open(dataSpec) }
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
          evictOnRefusal { upstream.read(buffer, offset, length) }

        private inline fun <T> evictOnRefusal(block: () -> T): T =
          try {
            block()
          } catch (e: java.io.IOException) {
            if (isRefusal(e) || isTruncation(e)) {
              mediaId?.let { id -> songUrlCache.keys.removeIf { it.startsWith("${id}_") } }
            }
            throw e
          }
      }
    }

  private fun isTruncation(error: Throwable): Boolean {
    var current: Throwable? = error
    val seen = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Throwable, Boolean>())
    while (current != null && seen.add(current)) {
      if (current is com.music.echo.playback.ChunkedDataSource.StreamTruncatedException) return true
      current = current.cause
    }
    return false
  }

  private fun isRefusal(error: Throwable): Boolean {
    var current: Throwable? = error
    val seen = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Throwable, Boolean>())
    while (current != null && seen.add(current)) {
      if (current is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) return true
      current = current.cause
    }
    return false
  }

  val downloadNotificationHelper =
    DownloadNotificationHelper(context, ExoDownloadService.CHANNEL_ID)

  @OptIn(DelicateCoroutinesApi::class)
  val downloadManager: DownloadManager =
    DownloadManager(
        context,
        databaseProvider,
        downloadCache,
        dataSourceFactory,
        Executors.newFixedThreadPool(3),
      )
      .apply {
        maxParallelDownloads = 3
        addListener(
          object : DownloadManager.Listener {
            override fun onDownloadChanged(
              downloadManager: DownloadManager,
              download: Download,
              finalException: Exception?,
            ) {
              downloads.update { map ->
                map.toMutableMap().apply { set(download.request.id, download) }
              }

              scope.launch {
                when (download.state) {
                  Download.STATE_COMPLETED -> {
                    val mediaId = download.request.id
                    val payload = decodePayload(download.request.data)
                    val timestamp =
                      if (download.updateTimeMs > 0) download.updateTimeMs
                      else System.currentTimeMillis()
                    val downloadDate =
                      LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneOffset.UTC)
                    persistCompletedDownload(mediaId, payload, downloadDate, download)
                  }
                  Download.STATE_FAILED -> {
                    val failedId = download.request.id
                    if (failedId in _pinnedIds.value && isFullyCachedInMediaStore(failedId)) {
                      // Quality-upgrade failed while a verified offline copy is already pinned:
                      // preserve the healthy pinned copy instead of hiding it from Library!
                      runCatching {
                        val existingPin = database.pinnedDownloadDao.getById(failedId)
                        if (existingPin != null && existingPin.needsQualityUpgrade) {
                          database.pinnedDownloadDao.upsert(existingPin.copy(needsQualityUpgrade = false))
                        }
                      }
                    } else {
                      database.updateDownloadedInfo(failedId, false, null)
                      if (failedId in _pinnedIds.value) {
                        unpinMedia(failedId)
                      }
                    }
                    if (!echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) {
                      echo.music.iad1tya.utils.DiagnosticReportClient.autoReportEvent(
                        context = context,
                        kind = echo.music.iad1tya.utils.DiagnosticKind.DOWNLOAD_ERROR,
                        category = echo.music.iad1tya.utils.DiagnosticCategory.NETWORK,
                        summary = "Download failed (reason=${download.failureReason})",
                      )
                    }
                  }
                  Download.STATE_REMOVING -> {
                    unpinMedia(download.request.id)
                  }
                  else -> {}
                }
              }
            }

            override fun onDownloadRemoved(
              downloadManager: DownloadManager,
              download: Download,
            ) {
              downloads.update { map ->
                map.toMutableMap().apply { remove(download.request.id) }
              }
              scope.launch { unpinMedia(download.request.id) }
            }
          },
        )
      }

  private suspend fun persistCompletedDownload(
    mediaId: String,
    payload: DownloadTrackPayload,
    downloadDate: LocalDateTime,
    download: Download?,
  ) {
    val existingInfo = runCatching { database.getSongByIdBlocking(mediaId) }.getOrNull()
    val existing = existingInfo?.song
    database.withTransaction {
      if (existing == null) {
        insert(
          SongEntity(
            id = mediaId,
            title = payload.title.ifBlank { "Unknown" },
            duration = payload.durationSec,
            thumbnailUrl = payload.thumbnailUrl,
            albumName = payload.albumName,
            explicit = payload.explicit,
            dateDownload = downloadDate,
            isDownloaded = true,
          ),
        )
      } else {
        val cleanTitle =
          if (existing.title.isBlank() || existing.title.equals("Unknown", true)) {
            payload.title.ifBlank { existing.title }
          } else existing.title
        update(
          existing.copy(
            title = cleanTitle,
            duration = if (existing.duration <= 0 && payload.durationSec > 0) payload.durationSec else existing.duration,
            thumbnailUrl = existing.thumbnailUrl ?: payload.thumbnailUrl,
            albumName = existing.albumName ?: payload.albumName,
            explicit = existing.explicit || payload.explicit,
            dateDownload = downloadDate,
            isDownloaded = true,
          ),
        )
      }
      if (existingInfo?.artists.isNullOrEmpty() && payload.artist.isNotBlank()) {
        val primary = payload.artist.split(",").map { it.trim() }.filter { it.isNotBlank() }
        primary.forEachIndexed { idx, name ->
          val artistId = "LA_${UUID.nameUUIDFromBytes(name.toByteArray())}"
          insert(ArtistEntity(id = artistId, name = name))
          insert(SongArtistMap(songId = mediaId, artistId = artistId, position = idx))
        }
      }
    }

    val contentLen =
      download?.contentLength?.takeIf { it > 0L }
        ?: ContentMetadata.getContentLength(downloadCache.getContentMetadata(mediaId))
          .takeIf { it > 0L }
        ?: existingInfo?.format?.contentLength
        ?: 0L
    val source =
      if (existingInfo?.format?.mimeType == "audio/mp4" && existingInfo.format?.itag == 0) {
        PinnedDownloadEntity.SOURCE_JIOSAAVN
      } else PinnedDownloadEntity.SOURCE_YOUTUBE

    val existingPin = runCatching { database.pinnedDownloadDao.getById(mediaId) }.getOrNull()
    val preservedType = existingPin?.collectionType ?: PinnedDownloadEntity.TYPE_SONG
    pinMediaInternal(
      PinnedDownloadEntity(
        mediaId = mediaId,
        collectionType = preservedType,
        source = source,
        pinnedBitrateBps = existingInfo?.format?.bitrate ?: 0,
        targetQuality = downloadQuality.name,
        needsQualityUpgrade = false,
        contentLength = contentLen,
        pinnedAtMs = System.currentTimeMillis(),
        isAutoDownload = payload.isAuto,
      ),
    )

    val artUrl = existing?.thumbnailUrl ?: payload.thumbnailUrl
    if (!artUrl.isNullOrBlank()) {
      OfflineArtworkStore.pin(context, "song:$mediaId", artUrl)
    }

    // Best-effort Canvas prefetch into 512 MB OfflineCanvasCache (runs on any connection by default).
    if (OfflineCanvasCache.shouldWriteToCache(context)) {
      val canvasTitle =
        existing?.title?.takeIf { it.isNotBlank() && !it.equals("Unknown", true) }
          ?: payload.title.takeIf { it.isNotBlank() && !it.equals("Unknown", true) }
      val canvasArtist =
        existingInfo?.artists?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() }
          ?: payload.artist.takeIf { it.isNotBlank() }
      if (!canvasTitle.isNullOrBlank() && !canvasArtist.isNullOrBlank()) {
        scope.launch {
          runCatching {
            val art =
              echo.music.iad1tya.ui.player.CanvasArtworkPlaybackCache.get(mediaId)
                ?: echo.music.iad1tya.applecanvas.AppleMusicCanvasProvider.getBySongArtist(
                  song = canvasTitle,
                  artist = canvasArtist,
                  album = existing?.albumName ?: payload.albumName.orEmpty(),
                )?.also {
                  echo.music.iad1tya.ui.player.CanvasArtworkPlaybackCache.put(mediaId, it)
                }
            val url = art?.preferredAnimationUrl
            if (!url.isNullOrBlank()) {
              OfflineCanvasCache.prefetchCanvas(
                context = context,
                databaseProvider = databaseProvider,
                videoUrl = url,
                okHttpClient = echo.music.iad1tya.ui.player.CanvasPlayerPool.sharedOkHttpClient,
              )
            }
          }
        }
      }
    }
  }

  /** Instantly pins a song already 100% present in `media_store` (`< 1 ms`, 0 bytes copied!). */
  suspend fun pinAlreadyCached(
    mediaId: String,
    payload: DownloadTrackPayload,
    needsQualityUpgrade: Boolean = false,
    collectionType: String = PinnedDownloadEntity.TYPE_SONG,
  ) {
    val now = LocalDateTime.now()
    val existingInfo = runCatching { database.getSongByIdBlocking(mediaId) }.getOrNull()
    val existing = existingInfo?.song
    database.withTransaction {
      if (existing == null) {
        insert(
          SongEntity(
            id = mediaId,
            title = payload.title,
            duration = payload.durationSec,
            thumbnailUrl = payload.thumbnailUrl,
            albumName = payload.albumName,
            explicit = payload.explicit,
            dateDownload = now,
            isDownloaded = true,
          ),
        )
      } else {
        update(
          existing.copy(
            title = if (existing.title.isBlank() || existing.title.equals("Unknown", true)) payload.title else existing.title,
            duration = if (existing.duration <= 0 && payload.durationSec > 0) payload.durationSec else existing.duration,
            thumbnailUrl = existing.thumbnailUrl ?: payload.thumbnailUrl,
            albumName = existing.albumName ?: payload.albumName,
            explicit = existing.explicit || payload.explicit,
            dateDownload = now,
            isDownloaded = true,
          ),
        )
      }
      if (existingInfo?.artists.isNullOrEmpty() && payload.artist.isNotBlank()) {
        payload.artist.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEachIndexed { idx, name ->
          val artistId = "LA_${UUID.nameUUIDFromBytes(name.toByteArray())}"
          insert(ArtistEntity(id = artistId, name = name))
          insert(SongArtistMap(songId = mediaId, artistId = artistId, position = idx))
        }
      }
    }
    val len =
      ContentMetadata.getContentLength(playerCache.getContentMetadata(mediaId))
        .takeIf { it > 0L }
        ?: existingInfo?.format?.contentLength
        ?: 0L
    pinMediaInternal(
      PinnedDownloadEntity(
        mediaId = mediaId,
        collectionType = collectionType,
        source = PinnedDownloadEntity.SOURCE_YOUTUBE,
        pinnedBitrateBps = existingInfo?.format?.bitrate ?: 0,
        targetQuality = downloadQuality.name,
        needsQualityUpgrade = needsQualityUpgrade,
        contentLength = len,
        pinnedAtMs = System.currentTimeMillis(),
        isAutoDownload = payload.isAuto,
      ),
    )
    (existing?.thumbnailUrl ?: payload.thumbnailUrl)?.let { art ->
      OfflineArtworkStore.pin(context, "song:$mediaId", art)
    }
  }

  /** Total locally stored bytes for [songIds] across download/player caches (deduped when unified). */
  fun totalOfflineBytes(songIds: Collection<String>): Long {
    var total = 0L
    songIds.distinct().forEach { id ->
      val dlBytes = runCatching { downloadCache.getCachedSpans(id).sumOf { it.length } }.getOrDefault(0L)
      if (dlBytes > 0L || isUnifiedCache) {
        total += dlBytes
      } else {
        total += runCatching { playerCache.getCachedSpans(id).sumOf { it.length } }.getOrDefault(0L)
      }
    }
    return total
  }

  private suspend fun pinMediaInternal(entity: PinnedDownloadEntity) {
    database.pinnedDownloadDao.upsert(entity)
    var updated = emptySet<String>()
    _pinnedIds.update { prev -> (prev + entity.mediaId).also { updated = it } }
    MediaStoreMigrator.writePinnedMirror(context, updated)
    AppModule.playerCacheEvictor?.updatePinnedKeys(playerCache, updated)
  }

  suspend fun unpinMedia(mediaId: String) {
    database.pinnedDownloadDao.delete(mediaId)
    database.updateDownloadedInfo(mediaId, false, null)
    var updated = emptySet<String>()
    _pinnedIds.update { prev -> (prev - mediaId).also { updated = it } }
    MediaStoreMigrator.writePinnedMirror(context, updated)
    AppModule.playerCacheEvictor?.updatePinnedKeys(playerCache, updated)
    OfflineArtworkStore.unpin(context, "song:$mediaId")
  }

  fun clearAllPinsMemory() {
    _pinnedIds.value = emptySet()
    MediaStoreMigrator.writePinnedMirror(context, emptySet())
    AppModule.playerCacheEvictor?.updatePinnedKeys(playerCache, emptySet())
  }

  private suspend fun cacheLyricsForDownload(
    mediaId: String,
    title: String,
    artist: String,
    duration: Int,
  ) {
    try {
      if (title.isBlank() || title.equals("Unknown", true)) return
      val providers =
        LyricsProviderRegistry.getDefaultProviderOrder().mapNotNull {
          LyricsProviderRegistry.getProviderByName(it)
        }
      var foundLyrics: String? = null
      var foundProvider: String? = null
      for (provider in providers) {
        if (!provider.isEnabled(context)) continue
        val res = provider.getLyrics(mediaId, title, artist, duration, null).getOrNull()
        if (res != null && res != LyricsEntity.LYRICS_NOT_FOUND && res.isNotBlank()) {
          foundLyrics = res
          foundProvider = provider.name
          if (LyricsUtils.hasSyncedLyrics(res)) break
        }
      }
      if (foundLyrics != null && foundProvider != null) {
        database.query {
          upsert(LyricsEntity(id = mediaId, lyrics = foundLyrics, provider = foundProvider))
        }
      }
    } catch (ce: kotlinx.coroutines.CancellationException) {
      throw ce
    } catch (e: Exception) {
      timber.log.Timber.tag("DownloadUtil").w(e, "Failed caching lyrics during download for $mediaId")
    }
  }

  fun isFullyCachedInMediaStore(mediaId: String): Boolean {
    val len =
      ContentMetadata.getContentLength(playerCache.getContentMetadata(mediaId))
        .takeIf { it > 0L }
        ?: return false
    return playerCache.isCached(mediaId, 0L, len)
  }

  init {
    scope.launch(Dispatchers.IO) {
      val result = mutableMapOf<String, Download>()
      try {
        downloadManager.downloadIndex.getDownloads().use { cursor ->
          while (cursor.moveToNext()) {
            result[cursor.download.request.id] = cursor.download
          }
        }
      } catch (e: Exception) {
        timber.log.Timber.tag("DownloadUtil").e(e, "Failed reading DownloadIndex; download state may be incomplete")
      }
      downloads.value = result

      MediaStoreMigrator.runIfNeeded(context, database, downloadCache) { ids ->
        _pinnedIds.value = ids
        AppModule.playerCacheEvictor?.updatePinnedKeys(playerCache, ids)
      }

      // If AppModule quarantined media_store on cold start, reconcile Room flags honestly.
      val resetFlag = java.io.File(context.filesDir, "media_store_reset_needed")
      if (resetFlag.exists()) {
        runCatching {
          database.withTransaction {
            val staleIds = pinnedDownloadDao.getAllIdsBlocking()
            pinnedDownloadDao.clear()
            staleIds.forEach { id -> updateDownloadedInfo(id, false, null) }
          }
          _pinnedIds.value = emptySet()
          MediaStoreMigrator.writePinnedMirror(context, emptySet())
          AppModule.playerCacheEvictor?.updatePinnedKeys(playerCache, emptySet())
          resetFlag.delete()
        }
      }

      // Keep pinnedIds mirrored live from Room
      launch {
        database.pinnedDownloadDao.observeAllIds().collect { ids ->
          val set = ids.toSet()
          _pinnedIds.value = set
          AppModule.playerCacheEvictor?.updatePinnedKeys(playerCache, set)
        }
      }
    }

    // Keep hot download preference snapshots fresh off the DownloadManager worker threads.
    scope.launch {
      context.dataStore.data
        .map {
          val saavn = runCatching { it[JioSaavnSourceEnabledKey] }.getOrNull() ?: true
          val meta = runCatching { it[DownloadWithMetadataKey] }.getOrNull() ?: true
          saavn to meta
        }
        .distinctUntilChanged()
        .collect { (saavn, meta) ->
          jioSaavnEnabledSnapshot = saavn
          downloadWithMetadataSnapshot = meta
        }
    }

    // Pause DownloadManager cleanly on Offline Mode or unmet Wi-Fi requirement.
    scope.launch {
      combine(
        context.dataStore.data
          .map { runCatching { it[DownloadOnWifiOnlyKey] }.getOrNull() ?: false }
          .distinctUntilChanged(),
        OfflineModeController.isEffectivelyOffline,
      ) { wifiOnly, isOffline -> wifiOnly to isOffline }
        .collectLatest { (wifiOnly, isOffline) ->
          if (isOffline) {
            downloadManager.pauseDownloads()
          } else {
            downloadManager.requirements =
              Requirements(if (wifiOnly) Requirements.NETWORK_UNMETERED else Requirements.NETWORK)
            downloadManager.resumeDownloads()
          }
        }
    }
  }

  fun getDownload(songId: String): Flow<Download?> = downloads.map { it[songId] }

  fun release() {
    scope.cancel()
  }

  companion object {
    const val AUTO_DOWNLOAD_DATA_PREFIX = "echomusic:auto-download:"
    private const val JSON_DATA_PREFIX = "cadence:meta:"
    private const val RESOLVE_STREAM_DEADLINE_MS = 20_000L
    private const val METADATA_DEADLINE_MS = 6_000L

    fun encodePayload(payload: DownloadTrackPayload): ByteArray {
      val json =
        JSONObject()
          .put("t", payload.title)
          .put("ar", payload.artist)
          .put("d", payload.durationSec)
          .put("th", payload.thumbnailUrl ?: "")
          .put("al", payload.albumName ?: "")
          .put("exp", payload.explicit)
          .put("auto", payload.isAuto)
      return (JSON_DATA_PREFIX + json.toString()).toByteArray(Charsets.UTF_8)
    }

    fun decodePayload(data: ByteArray): DownloadTrackPayload {
      val raw = androidx.media3.common.util.Util.fromUtf8Bytes(data)
      if (raw.startsWith(JSON_DATA_PREFIX)) {
        runCatching {
          val obj = JSONObject(raw.removePrefix(JSON_DATA_PREFIX))
          return DownloadTrackPayload(
            title = obj.optString("t").ifBlank { "Unknown" },
            artist = obj.optString("ar"),
            durationSec = obj.optInt("d", -1),
            thumbnailUrl = obj.optString("th").takeIf { it.isNotBlank() },
            albumName = obj.optString("al").takeIf { it.isNotBlank() },
            explicit = obj.optBoolean("exp", false),
            isAuto = obj.optBoolean("auto", false),
          )
        }
      }
      val isAuto = raw.startsWith(AUTO_DOWNLOAD_DATA_PREFIX)
      val title = raw.removePrefix(AUTO_DOWNLOAD_DATA_PREFIX).ifBlank { "Unknown" }
      return DownloadTrackPayload(title = title, isAuto = isAuto)
    }

    fun autoDownloadData(title: String): ByteArray =
      (AUTO_DOWNLOAD_DATA_PREFIX + title).toByteArray(Charsets.UTF_8)

    fun isAutomaticDownload(download: Download): Boolean {
      val raw = androidx.media3.common.util.Util.fromUtf8Bytes(download.request.data)
      return if (raw.startsWith(JSON_DATA_PREFIX)) {
        decodePayload(download.request.data).isAuto
      } else {
        raw.startsWith(AUTO_DOWNLOAD_DATA_PREFIX)
      }
    }

    fun automaticDownloadCount(downloads: Map<String, Download>): Int =
      downloads.values.count { isAutomaticDownload(it) && it.state != Download.STATE_FAILED }

    fun decodeDownloadTitle(data: ByteArray): String = decodePayload(data).title

    fun computeAggregate(
      songIds: Collection<String>?,
      downloads: Map<String, Download>,
      pinnedIds: Set<String> = emptySet(),
      isPreparing: Boolean = false,
      isPaused: Boolean = false,
      unavailableCount: Int = 0,
      hasActiveJob: Boolean = false,
      expectedTotalCount: Int = 0,
      matchedCount: Int = 0,
    ): CollectionDownloadAggregate {
      val safeUnavailable = unavailableCount.coerceAtLeast(0)
      val playableIds = songIds.orEmpty().distinct()
      val playableTotal = playableIds.size
      val displayTotal =
        maxOf(expectedTotalCount, playableTotal + safeUnavailable)

      if (isPreparing) {
        val effMatched = if (matchedCount > 0) matchedCount else playableTotal + safeUnavailable
        val prepFraction =
          if (displayTotal > 0) (effMatched.toFloat() / displayTotal.toFloat()).coerceIn(0.05f, 0.99f)
          else 0.15f
        return CollectionDownloadAggregate(
          status = CollectionDownloadStatus.PREPARING,
          completedCount = playableIds.count { it in pinnedIds || downloads[it]?.state == Download.STATE_COMPLETED },
          queuedCount = playableIds.count { downloads[it]?.state == Download.STATE_QUEUED || downloads[it]?.state == Download.STATE_DOWNLOADING },
          unavailableCount = safeUnavailable,
          matchedCount = effMatched.coerceAtMost(displayTotal.coerceAtLeast(effMatched)),
          totalCount = displayTotal,
          hasActiveJob = true,
          isPreparing = true,
          progressFraction = prepFraction,
        )
      }
      if (playableTotal == 0) {
        return CollectionDownloadAggregate(
          unavailableCount = safeUnavailable,
          totalCount = displayTotal,
          hasActiveJob = hasActiveJob,
        )
      }
      var completed = 0
      var queued = 0
      var failed = 0
      var partialWeight = 0f
      playableIds.forEach { id ->
        val d = downloads[id]
        when {
          id in pinnedIds || d?.state == Download.STATE_COMPLETED -> completed++
          d?.state == Download.STATE_DOWNLOADING -> {
            queued++
            val pct = d.percentDownloaded
            if (pct > 0f && !pct.isNaN()) {
              partialWeight += (pct / 100f).coerceIn(0f, 0.99f)
            }
          }
          d?.state == Download.STATE_QUEUED -> queued++
          d?.state == Download.STATE_FAILED -> failed++
        }
      }
      val unresolvedRemaining = (displayTotal - playableTotal - safeUnavailable).coerceAtLeast(0)
      val remaining = (playableTotal - completed - queued - failed).coerceAtLeast(0) + unresolvedRemaining
      val denom = displayTotal.coerceAtLeast(playableTotal).coerceAtLeast(1)
      val fraction = ((completed.toFloat() + partialWeight) / denom).coerceIn(0f, 1f)
      val status =
        when {
          completed == playableTotal && playableTotal > 0 && failed == 0 && queued == 0 && unresolvedRemaining == 0 ->
            CollectionDownloadStatus.COMPLETED
          isPaused && queued > 0 -> CollectionDownloadStatus.PAUSED
          queued > 0 -> CollectionDownloadStatus.DOWNLOADING
          failed > 0 -> CollectionDownloadStatus.PARTIAL_OR_FAILED
          hasActiveJob && completed > 0 && (completed < playableTotal || unresolvedRemaining > 0) ->
            CollectionDownloadStatus.PARTIAL_OR_FAILED
          else -> CollectionDownloadStatus.IDLE
        }
      return CollectionDownloadAggregate(
        status = status,
        completedCount = completed,
        queuedCount = queued,
        failedCount = failed,
        unavailableCount = safeUnavailable,
        remainingCount = remaining,
        matchedCount = playableTotal + safeUnavailable,
        totalCount = displayTotal,
        hasActiveJob = hasActiveJob,
        isPreparing = false,
        progressFraction = fraction,
      )
    }

    fun computeDownloadState(
      songIds: Collection<String>?,
      downloads: Map<String, Download>,
    ): Int {
      if (songIds.isNullOrEmpty()) return Download.STATE_STOPPED
      return if (songIds.all { downloads[it]?.state == Download.STATE_COMPLETED }) {
        Download.STATE_COMPLETED
      } else if (
        songIds.any {
          downloads[it]?.state == Download.STATE_QUEUED ||
            downloads[it]?.state == Download.STATE_DOWNLOADING
        }
      ) {
        Download.STATE_DOWNLOADING
      } else {
        Download.STATE_STOPPED
      }
    }

    fun hasDownload(songId: String, downloads: Map<String, Download>): Boolean {
      val state = downloads[songId]?.state
      return state == Download.STATE_COMPLETED ||
        state == Download.STATE_QUEUED ||
        state == Download.STATE_DOWNLOADING
    }
  }
}
