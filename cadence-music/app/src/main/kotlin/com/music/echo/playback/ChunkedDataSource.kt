package com.music.echo.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import echo.music.iad1tya.utils.InnerTubeXResolver
import echo.music.iad1tya.utils.PlayerClient
import java.io.IOException
import java.io.InterruptedIOException

/**
 * Fetches a stream as a run of bounded ranges instead of one open-ended read.
 *
 * googlevideo paces a continuous response down to roughly playback speed: ask for a whole track in
 * one request and it arrives at about 15kB/s, barely ahead of the rate it is being consumed at. Ask
 * for the same bytes as bounded ranges and each one is served at line rate — measured on the same
 * track, over the same connection, seconds apart:
 * ```
 *   GET (unbounded)               15.5 kB/s
 *   Range: bytes=0-2097151         5.7 MB/s
 * ```
 *
 * That is the difference between a player that can build a buffer and one that can only just keep
 * up, and it is why a stall never recovers into a cushion: there is no spare bandwidth to catch up
 * with.
 *
 * [AudioCache] already fetches this way — it is why read-ahead can put a whole track on disk in the
 * time between songs. This puts the player's own reads on the same footing, which matters for the
 * track being listened to right now: read-ahead deliberately never touches it (Media3 locks a cache
 * entry to one writer), so without this it is the one track that always streams throttled.
 *
 * Transparent to everything above it.
 * [CacheDataSource][androidx.media3.datasource.cache.CacheDataSource] sees one continuous stream of
 * the length it asked for. Bounded requests are split too, so no caller can exceed
 * [PlayerClient.rangeBytesFor].
 */
@UnstableApi
class ChunkedDataSource(
  private val upstream: DataSource,
  private val chunkBytes: Long,
  private val onChunkRetry: (() -> Unit)? = null,
) : DataSource {

  private var baseSpec: DataSpec? = null
  private var position = 0L
  private var totalLength = C.LENGTH_UNSET.toLong()
  private var bytesRemaining = 0L
  private var chunkRemaining = 0L
  private var chunkOpen = false
  private var rangeBytes = chunkBytes

  /** Set when the request can't be improved on (e.g. server ignored Range with 200), and is forwarded. */
  private var passthrough = false

  override fun addTransferListener(transferListener: TransferListener) {
    upstream.addTransferListener(transferListener)
  }

  /**
   * Opens either:
   * 1. Bounded ranged fetches for googlevideo URLs carrying `clen`, OR
   * 2. Bounded ranged fetches for non-googlevideo HTTP streams (JioSaavn, addons, Navidrome, Jellyfin)
   *    when the server responds with `206 Partial Content` + `Content-Range: bytes X-Y/TOTAL`.
   *    If the server responds `200 OK` (Range unsupported), falls back seamlessly to passthrough.
   */
  override fun open(dataSpec: DataSpec): Long {
    baseSpec = dataSpec
    position = dataSpec.position
    totalLength = C.LENGTH_UNSET.toLong()
    rangeBytes = minOf(chunkBytes, PlayerClient.rangeBytesFor(dataSpec.uri.toString()))

    val clenTotal = dataSpec.uri.getQueryParameter("clen")?.toLongOrNull()
    if (clenTotal != null) {
      passthrough = false
      totalLength = clenTotal
      val end =
        if (dataSpec.length == C.LENGTH_UNSET.toLong()) clenTotal
        else minOf(clenTotal, position + dataSpec.length)
      bytesRemaining = (end - position).coerceAtLeast(0L)
      if (bytesRemaining > 0) openChunk()
      return bytesRemaining
    }

    // Non-googlevideo HTTP stream: probe with a bounded Range chunk so JioSaavn/addons also get
    // resumable ranged reads instead of a single continuous transfer vulnerable to drops/timeouts.
    val scheme = dataSpec.uri.scheme?.lowercase()
    val canTryRangedProbe =
      (scheme == "http" || scheme == "https") &&
        dataSpec.length == C.LENGTH_UNSET.toLong() &&
        position >= 0L
    if (!canTryRangedProbe) {
      passthrough = true
      chunkOpen = true
      try {
        return upstream.open(dataSpec)
      } catch (e: Exception) {
        if (e !is InterruptedIOException) {
          val who = dataSpec.uri.host ?: dataSpec.uri.toString().take(120)
          timber.log.Timber.w(TAG, "$who refused the stream: ${e.message}")
          report(dataSpec, e)
        }
        throw e
      }
    }

    val probeSpec = dataSpec.buildUpon().setPosition(position).setLength(rangeBytes).build()
    try {
      val opened = openWithRetry(probeSpec)
      val parsedTotal = parseTotalLengthFromHeaders(upstream.responseHeaders)
      if (parsedTotal != null && parsedTotal > 0L) {
        passthrough = false
        totalLength = parsedTotal
        bytesRemaining = (parsedTotal - position).coerceAtLeast(0L)
        chunkRemaining =
          if (opened == C.LENGTH_UNSET.toLong()) minOf(rangeBytes, bytesRemaining)
          else minOf(opened, bytesRemaining)
        chunkOpen = true
        return bytesRemaining
      }
      // Server ignored Range or omitted Content-Range — read the opened response transparently.
      passthrough = true
      chunkOpen = true
      return opened
    } catch (e: Exception) {
      if (e is HttpDataSource.InvalidResponseCodeException && e.responseCode == 416) {
        val total416 = parseTotalLengthFromHeaders(e.headerFields)
        if (total416 != null && position >= total416) {
          bytesRemaining = 0L
          chunkRemaining = 0L
          chunkOpen = false
          return 0L
        }
      }
      if (e !is InterruptedIOException) {
        val who = dataSpec.uri.host ?: dataSpec.uri.toString().take(120)
        timber.log.Timber.w(TAG, "$who refused the stream: ${e.message}")
        report(dataSpec, e)
      }
      throw e
    }
  }

  private fun openWithRetry(spec: DataSpec): Long {
    var lastError: Exception? = null
    for (attempt in 0..MAX_TRANSIENT_RETRIES) {
      try {
        return upstream.open(spec)
      } catch (e: Exception) {
        if (e is InterruptedIOException || !isRetryableIoError(e) || attempt >= MAX_TRANSIENT_RETRIES) {
          throw e
        }
        lastError = e
        onChunkRetry?.invoke()
        val backoff = retryBackoffMs(attempt)
        timber.log.Timber.w(
          TAG,
          "transient open error on ${spec.uri.host}, retry #${attempt + 1} in ${backoff}ms: ${e.message}",
        )
        runCatching { upstream.close() }
        sleepInterruptible(backoff)
      }
    }
    throw lastError ?: IOException("Failed to open chunk after retries")
  }

  private fun openChunk() {
    val length = minOf(rangeBytes, bytesRemaining)
    val spec = requireNotNull(baseSpec).buildUpon().setPosition(position).setLength(length).build()
    val opened: Long
    try {
      opened = openWithRetry(spec)
    } catch (e: Exception) {
      if (e is HttpDataSource.InvalidResponseCodeException && e.responseCode == 416) {
        val total416 = parseTotalLengthFromHeaders(e.headerFields)
        if (total416 != null && position >= total416) {
          bytesRemaining = 0L
          chunkRemaining = 0L
          chunkOpen = false
          return
        }
      }
      if (e !is InterruptedIOException) {
        timber.log.Timber.w(
          TAG,
          "range $position-${position + length - 1} refused for " +
            "${spec.uri.getQueryParameter("c") ?: spec.uri.host}: ${e.message}",
        )
        report(spec, e)
      }
      throw e
    }
    chunkRemaining =
      if (opened == C.LENGTH_UNSET.toLong()) length
      else minOf(opened.coerceAtLeast(0L), bytesRemaining)
    chunkOpen = true
  }

  /**
   * Hands a refusal back to whoever minted the URL that was refused.
   */
  private fun report(spec: DataSpec, e: Exception) {
    if (e is HttpDataSource.InvalidResponseCodeException && e.responseCode in REFUSAL_HTTP_CODES) {
      InnerTubeXResolver.onRefused(spec.uri.toString())
    }
  }

  override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
    if (passthrough) return upstream.read(buffer, offset, length)
    if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

    var emptyRanges = 0
    var transientErrors = 0
    while (true) {
      if (chunkRemaining == 0L) {
        closeChunk()
        openChunk()
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
      }
      try {
        val read = upstream.read(buffer, offset, minOf(length.toLong(), chunkRemaining).toInt())
        if (read != C.RESULT_END_OF_INPUT) {
          position += read
          chunkRemaining -= read
          bytesRemaining -= read
          return read
        }
        chunkRemaining = 0L
        emptyRanges++
        if (emptyRanges >= MAX_EMPTY_RANGES) {
          baseSpec?.let { InnerTubeXResolver.onRefused(it.uri.toString()) }
          throw StreamTruncatedException(
            "Stream ended early: $bytesRemaining bytes missing after $MAX_EMPTY_RANGES empty ranges",
          )
        }
      } catch (e: IOException) {
        if (e is InterruptedIOException || !isRetryableIoError(e) || transientErrors >= MAX_TRANSIENT_RETRIES) {
          throw e
        }
        onChunkRetry?.invoke()
        val backoff = retryBackoffMs(transientErrors)
        transientErrors++
        timber.log.Timber.w(
          TAG,
          "transient read error at byte $position, Range-resuming retry #$transientErrors in ${backoff}ms: ${e.message}",
        )
        closeChunk()
        sleepInterruptible(backoff)
        chunkRemaining = 0L
      }
    }
  }

  /** The stream kept returning empty ranges while bytes were still owed. */
  class StreamTruncatedException(message: String) : IOException(message)

  private fun closeChunk() {
    if (chunkOpen) {
      runCatching { upstream.close() }
      chunkOpen = false
    }
  }

  override fun getUri(): Uri? = upstream.uri ?: baseSpec?.uri

  override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

  override fun close() {
    closeChunk()
    baseSpec = null
    totalLength = C.LENGTH_UNSET.toLong()
    bytesRemaining = 0L
    chunkRemaining = 0L
  }

  internal companion object {
    const val TAG = "EchoMusic"

    /** Enough to ride out a truncated range, not enough to hang on a dead one. */
    const val MAX_EMPTY_RANGES = 3

    /** Inline per-chunk Range-resume retries before propagating up to ExoPlayer. */
    const val MAX_TRANSIENT_RETRIES = 2

    /** Only permanent/range refusals should retire a client profile; never transient 429/500/503. */
    val REFUSAL_HTTP_CODES = setOf(403, 410, 416)

    private val CONTENT_RANGE_TOTAL_REGEX = Regex("""bytes\s+(?:\d+-\d+|\*)/(\d+)""", RegexOption.IGNORE_CASE)

    internal fun parseTotalLengthFromHeaders(headers: Map<String, List<String>>?): Long? {
      if (headers.isNullOrEmpty()) return null
      val value =
        headers.entries
          .firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
          ?.value
          ?.firstOrNull()
          ?: return null
      return CONTENT_RANGE_TOTAL_REGEX.find(value)?.groupValues?.getOrNull(1)?.toLongOrNull()
    }

    internal fun isRetryableHttpStatus(code: Int): Boolean = code in setOf(500, 502, 504)

    internal fun isRetryableIoError(e: Exception): Boolean {
      if (e is HttpDataSource.InvalidResponseCodeException) {
        return isRetryableHttpStatus(e.responseCode)
      }
      return e is java.net.SocketException ||
        e is java.net.SocketTimeoutException ||
        e is javax.net.ssl.SSLException ||
        e is java.io.EOFException ||
        e is IOException && e.cause !is HttpDataSource.InvalidResponseCodeException
    }

    internal fun retryBackoffMs(attempt: Int): Long {
      val base = 250L shl attempt.coerceIn(0, 2) // 250ms, 500ms, 1000ms
      val jitter = (kotlin.random.Random.nextDouble() * 0.3 - 0.15) * base
      return (base + jitter.toLong()).coerceAtLeast(150L)
    }

    private fun sleepInterruptible(ms: Long) {
      try {
        Thread.sleep(ms)
      } catch (ie: InterruptedException) {
        Thread.currentThread().interrupt()
        throw InterruptedIOException("Chunk retry backoff interrupted")
      }
    }
  }

  /** Wraps [upstream]'s sources so everything opened through it is ranged. */
  class Factory(
    private val upstream: DataSource.Factory,
    private val chunkBytes: Long,
    private val onChunkRetry: (() -> Unit)? = null,
  ) : DataSource.Factory {
    override fun createDataSource(): DataSource =
      ChunkedDataSource(upstream.createDataSource(), chunkBytes, onChunkRetry)
  }
}
