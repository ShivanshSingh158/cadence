package echo.music.iad1tya.podcast

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import echo.music.iad1tya.utils.PodcastOfflineCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/**
 * Coordinates N+1 prefetching for podcast & video playback:
 * - **Always (Wi-Fi + mobile data):** warms lightweight metadata JSON (chapters, transcript,
 *   show avatar, related videos) into [PodcastOfflineCache].
 * - **Wi-Fi only + > 1.5 GB free + non-battery-saver + non-thermal-throttle:** also warms the
 *   opening 256 KB video head into [VideoStreamCache] and notifies [onAudioHeadWarmRequested] to
 *   pre-cache the opening 2 minutes of audio into the shared `filesDir/media_store/` cache.
 */
object PodcastMediaPrefetcher {
  private const val TAG = "PodcastPrefetch"
  const val MIN_FREE_DISK_BYTES = 1_500L * 1024L * 1024L
  const val PREFETCH_AUDIO_HEAD_BYTES = 2L * 1024L * 1024L // ~2 min Opus/AAC talk audio
  const val PREFETCH_TIMEOUT_MS = 10_000L

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  @Volatile private var prefetchJob: Job? = null
  @Volatile private var lastMetadataPrefetchedId: String? = null
  @Volatile private var lastHeavyPrefetchedId: String? = null
  @Volatile private var lastVideoPrefetchedId: String? = null
  @Volatile private var activeVideoMode: Boolean = false

  /** Pure gating policy exposed for JVM unit tests. */
  fun shouldPrefetchHeavyMedia(
    isOnWifiOrUnmetered: Boolean,
    isPowerSaveMode: Boolean,
    freeDiskBytes: Long,
    isThermalThrottled: Boolean = false,
  ): Boolean =
    isOnWifiOrUnmetered && !isPowerSaveMode && !isThermalThrottled && freeDiskBytes > MIN_FREE_DISK_BYTES

  /** Updates video mode live so switching `VIDEO -> AUDIO` skips pending video resolution. */
  fun updateVideoMode(isVideoMode: Boolean) {
    activeVideoMode = isVideoMode
  }

  fun cancel() {
    prefetchJob?.cancel()
    prefetchJob = null
    // Reset committed IDs so returning to the same next episode after offline/cancel retries cleanly.
    lastHeavyPrefetchedId = null
    lastVideoPrefetchedId = null
  }

  /** Prefetches lightweight metadata + (when eligible) heavy N+1 media bytes for [nextVideoId]. */
  fun prefetchNext(
    context: Context,
    nextVideoId: String,
    nextTitle: String = "",
    nextShowName: String? = null,
    isVideoMode: Boolean = false,
    onAudioHeadWarmRequested: (suspend (videoId: String, headBytes: Long) -> Unit)? = null,
  ) {
    if (nextVideoId.isBlank()) return
    activeVideoMode = isVideoMode
    val alreadyMetaDone = lastMetadataPrefetchedId == nextVideoId
    val alreadyHeavyDone = lastHeavyPrefetchedId == nextVideoId
    val alreadyVideoDone = !isVideoMode || lastVideoPrefetchedId == nextVideoId
    if (alreadyMetaDone && alreadyHeavyDone && alreadyVideoDone) return

    prefetchJob?.cancel()
    val appCtx = context.applicationContext
    prefetchJob =
      scope.launch {
        try {
          val (metaResult, audioResult, videoResult) =
            kotlinx.coroutines.coroutineScope {
              val metaDeferred =
                async {
                  if (!alreadyMetaDone) {
                    if (PodcastOfflineCache.read(appCtx, nextVideoId) == null) {
                      val bundle =
                        withTimeoutOrNull(PREFETCH_TIMEOUT_MS) {
                          PodcastContentRepository.loadEnrichment(
                            videoId = nextVideoId,
                            fallbackDurationMs = 0L,
                          )
                        }
                      if (bundle != null) {
                        PodcastOfflineCache.write(appCtx, bundle)
                        Timber.tag(TAG).d("Warmed metadata JSON for next episode $nextVideoId")
                        true
                      } else false
                    } else true
                  } else true
                }

              val isWifi = AdaptiveAbrPolicy.isOnWifiOrUnmetered(appCtx)
              val pm = runCatching { appCtx.getSystemService(PowerManager::class.java) }.getOrNull()
              val powerSave = pm?.isPowerSaveMode == true
              val thermalThrottled =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                  runCatching {
                    (pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE) >=
                      PowerManager.THERMAL_STATUS_MODERATE
                  }.getOrDefault(false)
                } else false
              val freeBytes =
                runCatching { StatFs(appCtx.filesDir.absolutePath).availableBytes }.getOrDefault(0L)
              val allowHeavy = shouldPrefetchHeavyMedia(isWifi, powerSave, freeBytes, thermalThrottled)

              val audioDeferred =
                async {
                  if (allowHeavy && !alreadyHeavyDone && onAudioHeadWarmRequested != null) {
                    withTimeoutOrNull(PREFETCH_TIMEOUT_MS) {
                      onAudioHeadWarmRequested.invoke(nextVideoId, PREFETCH_AUDIO_HEAD_BYTES)
                      true
                    } ?: false
                  } else false
                }

              val videoDeferred =
                async {
                  if (allowHeavy && activeVideoMode && lastVideoPrefetchedId != nextVideoId) {
                    withTimeoutOrNull(PREFETCH_TIMEOUT_MS) {
                      val tracks = PodcastVideoProvider.resolveVideoTracks(nextVideoId, context = appCtx)
                      if (!activeVideoMode) return@withTimeoutOrNull false
                      val (netClass, downstreamKbps) = AdaptiveAbrPolicy.classifyNetwork(appCtx)
                      val estBps =
                        VideoStreamCache.currentEstimatedBitrateBps(appCtx)
                          .takeIf { it > 0L }
                          ?: AdaptiveAbrPolicy.estimateInitialBitrateBps(netClass, 0L, downstreamKbps)
                      // Match EXACT DASH starter rung used by InlinePodcastVideoSurface (kills cache miss!)
                      val candidate =
                        AdaptiveAbrPolicy.selectStartupPrewarmTrack(
                          videoTracks = tracks,
                          networkClass = netClass,
                          estimatedBitrateBps = estBps,
                        ) ?: tracks.firstOrNull()
                      val url = candidate?.videoUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
                        ?: return@withTimeoutOrNull false
                      VideoStreamCache.prewarmCdnHost(url)
                      VideoStreamCache.prewarmVideoHead(appCtx, url)
                      true
                    } ?: false
                  } else false
                }

              Triple(metaDeferred.await(), audioDeferred.await(), videoDeferred.await())
            }
          if (metaResult) lastMetadataPrefetchedId = nextVideoId
          if (audioResult) lastHeavyPrefetchedId = nextVideoId
          if (videoResult) lastVideoPrefetchedId = nextVideoId
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          Timber.tag(TAG).w(e, "Prefetch skipped for $nextVideoId")
        }
      }
  }
}
