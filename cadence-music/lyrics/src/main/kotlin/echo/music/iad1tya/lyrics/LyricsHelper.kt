package echo.music.iad1tya.lyrics

import android.content.Context
import android.util.LruCache
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.LyricsProviderOrderKey
import echo.music.iad1tya.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.playback.LyricsWithProvider
import echo.music.iad1tya.utils.NetworkConnectivityObserver
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import echo.music.iad1tya.utils.reportException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class LyricsHelper
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val networkConnectivity: NetworkConnectivityObserver,
) {

  private suspend fun resolveLyricsProviders(): List<LyricsProvider> {
    val orderString = context.dataStore[LyricsProviderOrderKey].orEmpty()
    return LyricsProviderRegistry.orderedProviderNames(orderString)
      .mapNotNull { LyricsProviderRegistry.getProviderByName(it) }
      .filter { it.isEnabled(context) }
  }

  private val lyricsCache = LruCache<String, LyricsWithProvider>(MAX_CACHE_SIZE)
  private val allLyricsCache = LruCache<String, List<LyricsResult>>(MAX_CACHE_SIZE)
  private val inFlightRequests = ConcurrentHashMap<String, Deferred<LyricsWithProvider>>()
  private val providerBreaker =
    echo.music.iad1tya.net.ProviderCircuitBreaker(
      failureThreshold = 3,
      cooldownMs = 60_000L,
    )
  private val fetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val currentLyricsJob = AtomicReference<Job?>(null)

  suspend fun getLyrics(mediaMetadata: MediaMetadata): LyricsWithProvider {
    val cached = lyricsCache.get(mediaMetadata.id)
    if (cached != null) {
      return cached
    }

    val isNetworkAvailable =
      try {
        networkConnectivity.isCurrentlyConnected()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        true
      }

    if (!isNetworkAvailable) {
      return LyricsWithProvider(LYRICS_NOT_FOUND, "Unknown", isTransientFailure = true)
    }

    // Shared fetches live in fetchScope, not the first caller's scope, so one caller being
    // cancelled (e.g. collectLatest on a song switch) can't fail the others awaiting it.
    val created =
      fetchScope.async(start = CoroutineStart.LAZY) { fetchFirstSyncedLyrics(mediaMetadata) }
    val existing = inFlightRequests.putIfAbsent(mediaMetadata.id, created)
    val shared =
      existing
        ?: created.also {
          it.invokeOnCompletion { inFlightRequests.remove(mediaMetadata.id, created) }
          it.start()
        }
    if (existing != null) created.cancel()
    return shared.await()
  }

  private suspend fun fetchFirstSyncedLyrics(mediaMetadata: MediaMetadata): LyricsWithProvider {
    val allProviders = resolveLyricsProviders()
    if (allProviders.isEmpty()) return LyricsWithProvider(LYRICS_NOT_FOUND, "Unknown")
    val providers = allProviders.filter { providerBreaker.isAllowed(it.name) }
    if (providers.isEmpty()) {
      return LyricsWithProvider(LYRICS_NOT_FOUND, "Unknown", isTransientFailure = true)
    }

    return coroutineScope {
      val outcomes = ConcurrentHashMap<String, ProviderOutcome>()
      val lyricsByProvider = ConcurrentHashMap<String, String>()
      val transientFailures = java.util.concurrent.atomic.AtomicInteger(0)
      val channel = Channel<Unit>(providers.size)
      val order = providers.map { it.name }

      providers.forEach { provider ->
        launch {
          val (lyrics, isTransient) = fetchLyricsFromProvider(provider, mediaMetadata)
          val usable = lyrics?.takeIf { it != LYRICS_NOT_FOUND && it.isNotBlank() }
          if (usable == null) {
            if (isTransient) transientFailures.incrementAndGet()
            outcomes[provider.name] = ProviderOutcome.FAILED
          } else {
            lyricsByProvider[provider.name] = usable
            outcomes[provider.name] =
              if (LyricsUtils.hasSyncedLyrics(usable)) ProviderOutcome.SYNCED
              else ProviderOutcome.UNSYNCED
          }
          channel.send(Unit)
        }
      }

      repeat(providers.size) {
        channel.receive()
        when (val choice = LyricsProviderRegistry.chooseProvider(order, outcomes)) {
          is ProviderChoice.Selected -> {
            val lyrics = lyricsByProvider[choice.name] ?: return@repeat
            coroutineContext.cancelChildren()
            val chosen = LyricsWithProvider(lyrics, choice.name)
            lyricsCache.put(mediaMetadata.id, chosen)
            return@coroutineScope chosen
          }
          ProviderChoice.None ->
            return@coroutineScope LyricsWithProvider(
              LYRICS_NOT_FOUND,
              "Unknown",
              isTransientFailure = transientFailures.get() > 0,
            )
          ProviderChoice.Pending -> Unit
        }
      }

      LyricsWithProvider(
        LYRICS_NOT_FOUND,
        "Unknown",
        isTransientFailure = transientFailures.get() > 0,
      )
    }
  }

  private suspend fun fetchLyricsFromProvider(
    provider: LyricsProvider,
    mediaMetadata: MediaMetadata,
  ): Pair<String?, Boolean> {
    var transientError = false
    var finished = false
    val timedOutOrResult =
      withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
        val out =
          try {
            val result =
              provider.getLyrics(
                mediaMetadata.id,
                mediaMetadata.title,
                mediaMetadata.artists.joinToString { it.name },
                mediaMetadata.duration,
                mediaMetadata.album?.title,
              )
            result
              .onSuccess { providerBreaker.recordSuccess(provider.name) }
              .getOrElse { err ->
                if (err is CancellationException) throw err
                // Trip circuit breaker on real IO/network/server failures, not normal 404/not-found.
                if (isBreakerFailure(err)) {
                  transientError = true
                  providerBreaker.recordFailure(provider.name)
                }
                if (!isExpectedNotFound(err)) {
                  reportException(err)
                }
                null
              }
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            if (isBreakerFailure(e)) {
              transientError = true
              providerBreaker.recordFailure(provider.name)
            }
            if (!isExpectedNotFound(e)) {
              reportException(e)
            }
            null
          }
        finished = true
        out
      }
    if (!finished) {
      transientError = true
      providerBreaker.recordFailure(provider.name)
    }
    return timedOutOrResult to transientError
  }

  private fun isExpectedNotFound(err: Throwable): Boolean {
    val status = (err as? io.ktor.client.plugins.ResponseException)?.response?.status?.value
    if (status == 404) return true
    if (err is IllegalStateException) {
      val msg = err.message.orEmpty()
      if (
        msg.contains("unavailable", ignoreCase = true) ||
          msg.contains("not found", ignoreCase = true) ||
          msg.contains("no lyrics", ignoreCase = true) ||
          msg.contains("no tracks", ignoreCase = true) ||
          msg.contains("failed to parse lyrics", ignoreCase = true)
      ) {
        return true
      }
    }
    return false
  }

  private fun isBreakerFailure(err: Throwable): Boolean {
    if (
      err is java.net.SocketTimeoutException ||
        err is java.net.ConnectException ||
        err is java.net.UnknownHostException ||
        err is java.io.IOException
    ) {
      return true
    }
    val status = (err as? io.ktor.client.plugins.ResponseException)?.response?.status?.value
    return status == 429 || (status != null && status >= 500)
  }

  suspend fun getAllLyrics(
    mediaId: String,
    songTitle: String,
    songArtists: String,
    duration: Int,
    album: String? = null,
    callback: (LyricsResult) -> Unit,
  ) {
    val cacheKey = "$songArtists-$songTitle".replace(" ", "")
    allLyricsCache.get(cacheKey)?.let { results ->
      results.forEach { callback(it) }
      return
    }

    val isNetworkAvailable =
      try {
        networkConnectivity.isCurrentlyConnected()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        true
      }

    if (!isNetworkAvailable) {
      return
    }

    val allResult = java.util.concurrent.CopyOnWriteArrayList<LyricsResult>()
    val allProviders = resolveLyricsProviders()
    val providers = allProviders.filter { providerBreaker.isAllowed(it.name) }
    if (providers.isEmpty()) {
      return
    }
    val newJob =
      fetchScope.launch {
        val jobs = providers.map { provider ->
          launch {
            val completed =
              withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
                try {
                  var gotAny = false
                  provider.getAllLyrics(mediaId, songTitle, songArtists, duration, album) { lyrics ->
                    gotAny = true
                    val result = LyricsResult(provider.name, lyrics)
                    allResult += result
                    callback(result)
                  }
                  if (gotAny) providerBreaker.recordSuccess(provider.name)
                  true
                } catch (e: CancellationException) {
                  throw e
                } catch (e: Exception) {
                  if (isBreakerFailure(e)) providerBreaker.recordFailure(provider.name)
                  if (!isExpectedNotFound(e)) reportException(e)
                  false
                }
              }
            if (completed == null) {
              providerBreaker.recordFailure(provider.name)
            }
          }
        }
        jobs.forEach { it.join() }
        if (allResult.isNotEmpty()) {
          allLyricsCache.put(cacheKey, allResult.toList())
        }
      }
    currentLyricsJob.getAndSet(newJob)?.cancel()
    try {
      newJob.join()
    } finally {
      currentLyricsJob.compareAndSet(newJob, null)
    }
  }

  fun cancelCurrentLyricsJob() {
    currentLyricsJob.getAndSet(null)?.cancel()
  }

  companion object {
    private const val MAX_CACHE_SIZE = 20
    private const val PROVIDER_TIMEOUT_MS = 5_000L
  }
}

data class LyricsResult(
  val providerName: String,
  val lyrics: String,
)
