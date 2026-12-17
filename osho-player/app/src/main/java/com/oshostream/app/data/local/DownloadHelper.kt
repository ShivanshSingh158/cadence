package com.oshostream.app.data.local

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.remote.OshoWorldClient
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.player.ExoCacheProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.Call
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext

enum class DownloadPhase {
    QUEUED,
    PREPARING,
    DOWNLOADING,
    VERIFYING,
    COMPLETE,
    FAILED
}

class DownloadHelper(
    private val context: Context,
    private val client: OshoWorldClient,
    private val youtubeClient: YouTubeSpokenClient,
    private val dao: OshoDao
) {
    enum class DownloadOutcome { SUCCESS, RETRY, FAILED }

    data class DownloadCachePromotionInfo(
        val promotedBytes: Long,
        val networkBytes: Long,
        val totalBytes: Long
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeCalls = ConcurrentHashMap<String, Call>()
    private val resolveGate = Semaphore(3)
    private val downloadGate = Semaphore(2)
    private val postProcessGate = Semaphore(1)

    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    private val _downloadPhases = MutableStateFlow<Map<String, DownloadPhase>>(emptyMap())
    val downloadPhases: StateFlow<Map<String, DownloadPhase>> = _downloadPhases.asStateFlow()

    private val _promotionStats = MutableStateFlow<Map<String, DownloadCachePromotionInfo>>(emptyMap())
    val promotionStats: StateFlow<Map<String, DownloadCachePromotionInfo>> = _promotionStats.asStateFlow()

    private val downloadsDir: File
        get() = File(context.filesDir, "downloads").apply { if (!exists()) mkdirs() }

    private fun workName(slug: String): String = "dl_$slug"

    fun startDownload(episode: DiscourseEpisode) {
        if (_downloadProgress.value.containsKey(episode.slug)) return
        if (!ExoCacheProvider.hasEnoughStorageBytes(context, 48L * 1024L * 1024L)) {
            ExoCacheProvider.clearTransientMediaCaches(context)
        }
        _downloadProgress.update { it + (episode.slug to 0.01f) }
        _downloadPhases.update { it + (episode.slug to DownloadPhase.QUEUED) }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresStorageNotLow(true)
            .build()
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(DownloadWorker.buildInputData(episode))
            .setConstraints(constraints)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .addTag(workName(episode.slug))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName(episode.slug),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    @OptIn(UnstableApi::class)
    suspend fun performDownloadSync(episode: DiscourseEpisode): DownloadOutcome {
        _downloadProgress.update { it + (episode.slug to 0.01f) }
        _downloadPhases.update { it + (episode.slug to DownloadPhase.PREPARING) }
        var terminalPhase = DownloadPhase.FAILED
        return try {
            val isYt = !episode.slug.startsWith("rss_ep:") && (
                YouTubeSpokenClient.isYouTubeSlug(episode.slug) ||
                    episode.audioUrl.startsWith("ytv:") ||
                    episode.sourceType != ContentSource.OSHO_WORLD
                )

            val (resolved, downloadUrl, candidateCacheKeys) = resolveGate.withPermit {
                val res = if (!isYt && episode.audioUrl.isBlank()) {
                    client.fetchEpisodeDetail(
                        episode.slug,
                        episode.seriesSlug,
                        episode.seriesTitle,
                        episode.index
                    )
                } else {
                    episode
                }
                val url: String
                val keys: List<String>
                if (isYt) {
                    val ytRef = res.audioUrl.ifBlank { res.slug }
                    val tracks = youtubeClient.resolveAudioTracks(ytRef)
                    val chosen = tracks.firstOrNull()
                    url = chosen?.streamUrl.orEmpty()
                    val ytId = res.slug
                        .removePrefix("ytv_t:")
                        .removePrefix("ytv_orig:")
                        .removePrefix("ytv:")
                        .removePrefix("ytc_ep:")
                        .substringBefore(":")
                    keys = buildList {
                        if (chosen != null) add("ytv_t:$ytId:${chosen.trackKey}")
                        add("ytv_t:$ytId:orig")
                    }.distinct()
                } else {
                    url = res.audioUrl
                    keys = listOf("osho:${res.slug}")
                }
                Triple(res, url, keys)
            }

            if (downloadUrl.isBlank()) {
                return DownloadOutcome.FAILED
            }

            downloadGate.withPermit {
                _downloadPhases.update { it + (resolved.slug to DownloadPhase.DOWNLOADING) }
                val safeName = resolved.slug.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val ext = when {
                    !isYt -> "mp3"
                    downloadUrl.contains("mime=audio%2Fwebm", true) || downloadUrl.contains("mime=audio/webm", true) -> "webm"
                    else -> "m4a"
                }
                val targetFile = File(downloadsDir, "$safeName.$ext")
                val tempFile = File(downloadsDir, "$safeName.tmp")
                val existingBytes = if (tempFile.exists() && tempFile.length() >= 1024L) tempFile.length() else 0L

                val initialPromoMatch = ExoCacheProvider.inspectCacheForDownload(
                    context = context,
                    candidateKeys = candidateCacheKeys,
                    targetUrl = downloadUrl
                )
                var usedPromotion = false
                if (initialPromoMatch != null && initialPromoMatch.cachedBytes > 0L) {
                    val remoteTotal = probeRemoteContentLength(resolved.slug, downloadUrl)
                    val verifiedPromo = ExoCacheProvider.inspectCacheForDownload(
                        context = context,
                        candidateKeys = candidateCacheKeys,
                        targetUrl = downloadUrl,
                        remoteTotalLength = remoteTotal
                    )
                    if (verifiedPromo != null) {
                        usedPromotion = runCatching {
                            downloadWithCachePromotion(
                                episodeSlug = resolved.slug,
                                downloadUrl = downloadUrl,
                                cacheKey = verifiedPromo.cacheKey,
                                remoteTotalLength = remoteTotal,
                                tempFile = tempFile,
                                existingBytes = existingBytes
                            )
                            true
                        }.onFailure { err ->
                            if (err is CancellationException) throw err
                        }.getOrDefault(false)
                    }
                }

                if (!usedPromotion) {
                    val resumeFrom = if (tempFile.exists() && tempFile.length() >= 1024L) tempFile.length() else 0L
                    downloadDirectHttp(
                        episodeSlug = resolved.slug,
                        downloadUrl = downloadUrl,
                        tempFile = tempFile,
                        existingBytes = resumeFrom
                    )
                }

                _downloadPhases.update { it + (resolved.slug to DownloadPhase.VERIFYING) }
                if (targetFile.exists()) targetFile.delete()
                val renamed = tempFile.renameTo(targetFile)
                if (!renamed || !targetFile.exists() || targetFile.length() < 1024L) {
                    return DownloadOutcome.RETRY
                }

                dao.upsertDownload(
                    DownloadEntity(
                        episodeSlug = resolved.slug,
                        seriesSlug = resolved.seriesSlug,
                        seriesTitle = resolved.seriesTitle,
                        episodeTitle = resolved.title,
                        audioUrl = resolved.audioUrl,
                        localPath = targetFile.absolutePath,
                        fileSizeBytes = targetFile.length(),
                        durationMs = resolved.durationMs,
                        imageUrl = resolved.imageUrl
                    )
                )
                // Extract normalized 120-bin voice waveform asynchronously under isolated postProcessGate
                scope.launch {
                    postProcessGate.withPermit {
                        val peaks = MediaProcessingUtils.extractAudioWaveformPeaks(targetFile.absolutePath, targetBins = 120)
                        if (peaks.isNotEmpty()) {
                            dao.updateDownloadWaveform(resolved.slug, MediaProcessingUtils.encodeWaveformCsv(peaks))
                        }
                    }
                }
                terminalPhase = DownloadPhase.COMPLETE
                DownloadOutcome.SUCCESS
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Keep partial .tmp on transient network interruption so retry resumes via HTTP Range
            DownloadOutcome.RETRY
        } finally {
            activeCalls.remove(episode.slug)
            _downloadProgress.update { it - episode.slug }
            _downloadPhases.update { current ->
                if (terminalPhase == DownloadPhase.COMPLETE) current - episode.slug
                else current + (episode.slug to DownloadPhase.FAILED)
            }
        }
    }

    private fun probeRemoteContentLength(episodeSlug: String, downloadUrl: String): Long {
        return runCatching {
            val req = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                .header("Range", "bytes=0-0")
                .build()
            val call = client.httpClient.newCall(req)
            activeCalls[episodeSlug] = call
            call.execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) return@use -1L
                val cr = resp.header("Content-Range").orEmpty()
                val slashIdx = cr.lastIndexOf('/')
                if (slashIdx > 0) {
                    cr.substring(slashIdx + 1).trim().toLongOrNull()?.let { total ->
                        if (total > 0L) return@use total
                    }
                }
                if (resp.code == 200) {
                    resp.body?.contentLength()?.takeIf { it > 0L } ?: -1L
                } else -1L
            }
        }.getOrDefault(-1L)
    }

    @OptIn(UnstableApi::class)
    private suspend fun downloadWithCachePromotion(
        episodeSlug: String,
        downloadUrl: String,
        cacheKey: String,
        remoteTotalLength: Long,
        tempFile: File,
        existingBytes: Long
    ) {
        if (remoteTotalLength > 0L && existingBytes >= remoteTotalLength) {
            _promotionStats.update {
                it + (episodeSlug to DownloadCachePromotionInfo(promotedBytes = 0L, networkBytes = 0L, totalBytes = existingBytes))
            }
            return
        }
        val networkBytesCounter = AtomicLong(0L)
        val trackedCallFactory = Call.Factory { req ->
            client.httpClient.newCall(req).also { activeCalls[episodeSlug] = it }
        }
        val dataSource = ExoCacheProvider.buildDownloadPromotionDataSource(
            context = context,
            okHttpCallFactory = trackedCallFactory,
            networkBytesCounter = networkBytesCounter
        )
        val spec = DataSpec.Builder()
            .setUri(Uri.parse(downloadUrl))
            .setKey(cacheKey)
            .setPosition(existingBytes)
            .setLength(C.LENGTH_UNSET.toLong())
            .build()

        val openedLen = dataSource.open(spec)
        val totalBytes = when {
            remoteTotalLength > 0L -> remoteTotalLength
            openedLen != C.LENGTH_UNSET.toLong() && openedLen > 0L -> existingBytes + openedLen
            else -> -1L
        }
        var downloaded = existingBytes
        var lastProgressEmitMs = 0L
        try {
            FileOutputStream(tempFile, existingBytes > 0L).use { output ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    coroutineContext.ensureActive()
                    val read = dataSource.read(buffer, 0, buffer.size)
                    if (read == C.RESULT_END_OF_INPUT || read == -1) break
                    if (read > 0) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (totalBytes > 0L && now - lastProgressEmitMs >= 300L) {
                            lastProgressEmitMs = now
                            val pct = (downloaded.toFloat() / totalBytes).coerceIn(0.01f, 0.99f)
                            _downloadProgress.update { it + (episodeSlug to pct) }
                        }
                    }
                }
            }
            val copiedBytes = (downloaded - existingBytes).coerceAtLeast(0L)
            val netBytes = networkBytesCounter.get().coerceIn(0L, copiedBytes)
            val promotedBytes = (copiedBytes - netBytes).coerceAtLeast(0L)
            _promotionStats.update {
                it + (episodeSlug to DownloadCachePromotionInfo(
                    promotedBytes = promotedBytes,
                    networkBytes = netBytes,
                    totalBytes = downloaded
                ))
            }
        } finally {
            runCatching { dataSource.close() }
        }
    }

    private suspend fun downloadDirectHttp(
        episodeSlug: String,
        downloadUrl: String,
        tempFile: File,
        existingBytes: Long
    ) {
        val reqBuilder = Request.Builder()
            .url(downloadUrl)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }

        val call = client.httpClient.newCall(reqBuilder.build())
        activeCalls[episodeSlug] = call
        call.execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 206) throw IllegalStateException("HTTP ${resp.code}")
            val body = resp.body ?: throw IllegalStateException("Empty body")
            val isPartialResume = resp.code == 206 && existingBytes > 0L
            val remainingBytes = body.contentLength()
            val totalBytes = if (remainingBytes > 0L) {
                if (isPartialResume) existingBytes + remainingBytes else remainingBytes
            } else -1L
            var downloaded = if (isPartialResume) existingBytes else 0L
            var lastProgressEmitMs = 0L

            body.byteStream().use { input ->
                FileOutputStream(tempFile, isPartialResume).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        coroutineContext.ensureActive()
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (totalBytes > 0 && now - lastProgressEmitMs >= 400L) {
                            lastProgressEmitMs = now
                            val pct = (downloaded.toFloat() / totalBytes).coerceIn(0.01f, 0.99f)
                            _downloadProgress.update { it + (episodeSlug to pct) }
                        }
                    }
                }
            }
            _promotionStats.update {
                it + (episodeSlug to DownloadCachePromotionInfo(
                    promotedBytes = existingBytes,
                    networkBytes = (downloaded - existingBytes).coerceAtLeast(0L),
                    totalBytes = downloaded
                ))
            }
        }
    }

    fun cancelDownload(slug: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(slug))
        activeCalls.remove(slug)?.cancel()
        _downloadProgress.update { it - slug }
        scope.launch {
            val safeName = slug.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            File(downloadsDir, "$safeName.tmp").delete()
        }
    }

    fun cancelAllDownloads() {
        _downloadProgress.value.keys.toList().forEach(::cancelDownload)
    }

    /**
     * Downloads video (capped <=720p H.264/MP4) + reuses/downloads AAC audio, then muxes them
     * locally via Android [android.media.MediaMuxer] so `Switch to Video` works 100% offline.
     */
    suspend fun downloadVideoForOffline(episode: DiscourseEpisode): Boolean {
        val isYt = !episode.slug.startsWith("rss_ep:") && (
            YouTubeSpokenClient.isYouTubeSlug(episode.slug) ||
                episode.audioUrl.startsWith("ytv:") ||
                episode.sourceType != ContentSource.OSHO_WORLD
            )
        if (!isYt) return false
        return try {
            _downloadProgress.update { it + (episode.slug to 0.02f) }
            val existingDl = dao.getDownload(episode.slug)
            if (existingDl == null || !File(existingDl.localPath).exists()) {
                val out = performDownloadSync(episode)
                if (out != DownloadOutcome.SUCCESS) return false
            }
            val audioEntity = dao.getDownload(episode.slug) ?: return false
            val audioFile = File(audioEntity.localPath)
            if (!audioFile.exists()) return false

            val chosenVideo = resolveGate.withPermit {
                val ytRef = episode.audioUrl.ifBlank { episode.slug }
                val vidTracks = youtubeClient.resolveVideoTracks(ytRef)
                vidTracks
                    .filter { it.mimeType.contains("mp4", true) && it.height <= 720 }
                    .maxByOrNull { it.height }
                    ?: vidTracks.firstOrNull { it.height <= 720 }
                    ?: vidTracks.firstOrNull()
            } ?: return false

            val safeName = episode.slug.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val vidTemp = File(downloadsDir, "${safeName}_vid.tmp")
            val finalVideoMp4 = File(downloadsDir, "${safeName}_video.mp4")

            // MediaMuxer MPEG_4 requires AAC (audio/mp4); if offline audio is HQ Opus (.webm), fetch AAC temp copy for muxing
            val aacMuxTemp = if (audioFile.extension.equals("webm", ignoreCase = true)) {
                val aacUrl = resolveGate.withPermit {
                    val ytRef = episode.audioUrl.ifBlank { episode.slug }
                    youtubeClient.resolveAudioTracks(ytRef, dataSaver = true)
                        .firstOrNull { it.mimeType == "audio/mp4" }?.streamUrl
                }
                if (aacUrl.isNullOrBlank()) return false
                File(downloadsDir, "${safeName}_aac.tmp").also { tmp ->
                    downloadGate.withPermit {
                        downloadDirectHttp(
                            episodeSlug = episode.slug,
                            downloadUrl = aacUrl,
                            tempFile = tmp,
                            existingBytes = 0L
                        )
                    }
                }
            } else null
            val muxAudioInput = aacMuxTemp ?: audioFile

            downloadGate.withPermit {
                downloadDirectHttp(
                    episodeSlug = episode.slug,
                    downloadUrl = chosenVideo.streamUrl,
                    tempFile = vidTemp,
                    existingBytes = 0L
                )
            }
            val muxed = postProcessGate.withPermit {
                MediaProcessingUtils.muxAudioAndVideoToMp4(muxAudioInput, vidTemp, finalVideoMp4)
            }
            vidTemp.delete()
            aacMuxTemp?.delete()
            if (muxed && finalVideoMp4.exists()) {
                dao.updateDownloadVideoPath(episode.slug, finalVideoMp4.absolutePath)
                true
            } else {
                false
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            false
        } finally {
            activeCalls.remove(episode.slug)
            _downloadProgress.update { it - episode.slug }
        }
    }

    fun deleteDownload(slug: String) {
        cancelDownload(slug)
        scope.launch {
            val entity = dao.getDownload(slug)
            if (entity != null) {
                File(entity.localPath).delete()
                entity.localVideoPath?.let { File(it).delete() }
                dao.deleteDownload(slug)
            }
        }
    }
}
