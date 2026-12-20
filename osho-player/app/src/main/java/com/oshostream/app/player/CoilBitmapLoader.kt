package com.oshostream.app.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import coil.imageLoader
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Echo-aligned session artwork loader:
 * - Reuses Coil's single shared MemoryCache/DiskCache with consistent 512px cache keys (no
 *   duplicate 32 MB LruCache) so track transitions publish already-completed Futures when warm.
 * - Deduplicates concurrent fetches via [inFlight] and enforces a bounded 6s network timeout with
 *   disk-cache READ_ONLY fallback on transient errors.
 */
@UnstableApi
class CoilBitmapLoader(private val context: Context, private val scope: CoroutineScope) :
  BitmapLoader {

  private val targetSize = 512
  private val timeoutMs = 6_000L

  private val inFlight = ConcurrentHashMap<String, ListenableFuture<Bitmap>>()

  override fun supportsMimeType(mimeType: String): Boolean = mimeType.startsWith("image/")

  override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> =
    try {
      BitmapFactory.decodeByteArray(data, 0, data.size)?.let {
        Futures.immediateFuture(it.squared())
      } ?: Futures.immediateFailedFuture(IOException("Failed to decode notification bitmap bytes"))
    } catch (e: Exception) {
      Futures.immediateFailedFuture(e)
    }

  fun prefetch(uri: Uri?) {
    if (uri == null) return
    loadBitmap(uri)
  }

  override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
    val rawKey = uri.toString()
    val cacheKey = "notification_art_${targetSize}_$rawKey"
    val memKey = MemoryCache.Key(cacheKey)
    context.imageLoader.memoryCache
      ?.get(memKey)
      ?.bitmap
      ?.takeIf { !it.isRecycled && it.config != Bitmap.Config.HARDWARE }
      ?.let {
        return Futures.immediateFuture(it)
      }
    inFlight[cacheKey]?.let {
      return it
    }
    val future = SettableFuture.create<Bitmap>()
    val existing = inFlight.putIfAbsent(cacheKey, future)
    if (existing != null) return existing

    scope.launch(Dispatchers.IO) {
      try {
        val request =
          ImageRequest.Builder(context)
            .data(uri)
            .size(targetSize)
            .allowHardware(false)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .build()
        var result = withTimeoutOrNull(timeoutMs) { context.imageLoader.execute(request) }
        if (result == null || result is ErrorResult) {
          val cacheRequest = request.newBuilder().networkCachePolicy(CachePolicy.DISABLED).build()
          result = withTimeoutOrNull(timeoutMs) { context.imageLoader.execute(cacheRequest) }
        }
        when (result) {
          is SuccessResult -> {
            val bmp = result.drawable.toBitmap().copySafeSoftware().squared()
            context.imageLoader.memoryCache?.set(memKey, MemoryCache.Value(bmp))
            future.set(bmp)
          }
          is ErrorResult -> future.setException(result.throwable)
          else -> future.setException(IOException("Timed out loading artwork from $uri"))
        }
      } catch (t: Throwable) {
        future.setException(t)
      } finally {
        inFlight.remove(cacheKey, future)
      }
    }
    return future
  }

  private fun Bitmap.copySafeSoftware(): Bitmap {
    if (isRecycled) return Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    return if (config == Bitmap.Config.HARDWARE) {
      copy(Bitmap.Config.ARGB_8888, false) ?: this
    } else {
      this
    }
  }

  private fun Bitmap.squared(): Bitmap {
    if (width == height || width <= 0 || height <= 0) return this
    val side = minOf(width, height)
    return Bitmap.createBitmap(this, (width - side) / 2, (height - side) / 2, side, side)
  }
}
