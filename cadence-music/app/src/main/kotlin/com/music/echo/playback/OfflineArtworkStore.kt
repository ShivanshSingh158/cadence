package echo.music.iad1tya.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import coil3.intercept.Interceptor
import coil3.request.CachePolicy
import coil3.request.ImageResult
import coil3.request.SuccessResult
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/**
 * Ref-counted persistent HD artwork store under `filesDir/artwork_offline/`.
 *
 * Unlike Coil's ephemeral `cacheDir/coil/`, Android never auto-purges `filesDir/`. Every pinned
 * song, album, playlist, artist, and podcast episode can pin its cover art here so offline mode
 * always displays crisp artwork with zero network requests.
 */
object OfflineArtworkStore {
  private const val TAG = "OfflineArtworkStore"
  private const val DIR_NAME = "artwork_offline"
  private const val INDEX_FILE = "_refs.json"
  private const val MAX_DIM_PX = 800
  private const val JPEG_QUALITY = 84
  const val DEFAULT_MAX_BYTES = 128L * 1024L * 1024L

  private val lock = Any()
  private val urlToHash = ConcurrentHashMap<String, String>()
  private val refs = ConcurrentHashMap<String, MutableSet<String>>()
  @Volatile private var rootDir: File? = null
  @Volatile private var initialized = false
  @Volatile private var softCapBytes: Long = DEFAULT_MAX_BYTES
  private var trackedTotalBytes: Long = -1L

  private val client by lazy {
    echo.music.iad1tya.net.CadenceHttpClient.base.newBuilder()
      .followRedirects(true)
      .build()
  }

  fun setSoftCapBytes(maxBytes: Long) {
    softCapBytes = maxBytes.coerceAtLeast(16L * 1024L * 1024L)
  }

  fun init(context: Context) {
    if (initialized) return
    synchronized(lock) {
      if (initialized) return
      val dir = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }
      rootDir = dir
      val idx = File(dir, INDEX_FILE)
      if (idx.isFile) {
        runCatching {
          val obj = JSONObject(idx.readText())
          val hashes = obj.optJSONObject("refs")
          hashes?.keys()?.forEach { hash ->
            val arr = hashes.optJSONArray(hash) ?: return@forEach
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
              arr.optString(i).takeIf { it.isNotBlank() }?.let(set::add)
            }
            if (set.isNotEmpty()) refs[hash] = set
          }
          val map = obj.optJSONObject("urls")
          map?.keys()?.forEach { normUrl ->
            map.optString(normUrl).takeIf { it.isNotBlank() }?.let { urlToHash[normUrl] = it }
          }
        }.onFailure { Timber.tag(TAG).w(it, "Failed to read artwork index; starting fresh") }
      }
      initialized = true
    }
  }

  internal fun normalizeUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return trimmed
    // Strip Google / YouTube dynamic sizing suffixes (=w544-h544..., =s1200..., =h544...)
    val isGoogleHost =
      trimmed.contains("googleusercontent.com", ignoreCase = true) ||
        trimmed.contains("ggpht.com", ignoreCase = true)
    if (isGoogleHost) {
      val idx = Regex("""=[whs]\d+""").find(trimmed)?.range?.first
      if (idx != null && idx > 0) return trimmed.substring(0, idx)
    }
    // Strip query strings on Spotify / Apple / ytimg CDN variants so sizes share one file
    val isCdnVariant =
      trimmed.contains("i.scdn.co", ignoreCase = true) ||
        trimmed.contains("mzstatic.com", ignoreCase = true) ||
        trimmed.contains("ytimg.com", ignoreCase = true)
    if (isCdnVariant) {
      return trimmed.substringBefore("?").ifBlank { trimmed }
    }
    return trimmed.substringBefore("=w").ifBlank { trimmed }
  }

  private fun hashOf(key: String): String {
    val md = MessageDigest.getInstance("SHA-256")
    return md.digest(key.toByteArray(Charsets.UTF_8)).take(16).joinToString("") { "%02x".format(it) }
  }

  fun fileForUrl(context: Context, rawUrl: String?): File? {
    if (rawUrl.isNullOrBlank() || (!rawUrl.startsWith("http://") && !rawUrl.startsWith("https://"))) {
      return null
    }
    init(context)
    val dir = rootDir ?: return null
    val norm = normalizeUrl(rawUrl)
    val hash = urlToHash[norm] ?: hashOf(norm)
    val file = File(dir, "$hash.jpg")
    return file.takeIf { it.isFile && it.length() > 0L }
  }

  private fun decodeDownsampled(bytes: ByteArray, maxDim: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sampleSize = 1
    val largest = maxOf(bounds.outWidth, bounds.outHeight)
    while (largest / (sampleSize * 2) >= maxDim) {
      sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
  }

  suspend fun pin(context: Context, ownerKey: String, rawUrl: String?): Boolean =
    withContext(Dispatchers.IO) {
      if (rawUrl.isNullOrBlank() || (!rawUrl.startsWith("http://") && !rawUrl.startsWith("https://"))) {
        return@withContext false
      }
      init(context)
      val dir = rootDir ?: return@withContext false
      val norm = normalizeUrl(rawUrl)
      val hash = hashOf(norm)
      val target = File(dir, "$hash.jpg")

      var newlyWrittenBytes = 0L
      if (!target.isFile || target.length() == 0L) {
        val fetched =
          runCatching {
            val req = Request.Builder().url(rawUrl).build()
            client.newCall(req).execute().use { resp ->
              if (!resp.isSuccessful) return@use false
              val bytes = resp.body?.bytes() ?: return@use false
              val decoded = decodeDownsampled(bytes, MAX_DIM_PX) ?: return@use false
              val scaled = scaleDownIfNeeded(decoded, MAX_DIM_PX)
              val tmp = File(dir, "$hash.tmp")
              tmp.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
              }
              if (scaled !== decoded) scaled.recycle()
              decoded.recycle()
              if (tmp.renameTo(target)) {
                newlyWrittenBytes = target.length()
                true
              } else {
                false
              }
            }
          }.getOrDefault(false)
        if (!fetched) return@withContext false
      }

      synchronized(lock) {
        urlToHash[norm] = hash
        refs.getOrPut(hash) { mutableSetOf() }.add(ownerKey)
        if (newlyWrittenBytes > 0L) {
          if (trackedTotalBytes >= 0L) trackedTotalBytes += newlyWrittenBytes
          if (trackedTotalBytes < 0L || trackedTotalBytes > softCapBytes) {
            trimToMaxBytesLocked(dir, softCapBytes)
          }
        }
        persistIndexLocked(dir)
      }
      true
    }

  fun unpin(context: Context, ownerKey: String) {
    init(context)
    val dir = rootDir ?: return
    synchronized(lock) {
      val iterator = refs.entries.iterator()
      var changed = false
      while (iterator.hasNext()) {
        val (hash, owners) = iterator.next()
        if (owners.remove(ownerKey)) {
          changed = true
          if (owners.isEmpty()) {
            iterator.remove()
            val file = File(dir, "$hash.jpg")
            val len = file.length()
            if (runCatching { file.delete() }.getOrDefault(false) && trackedTotalBytes >= 0L) {
              trackedTotalBytes = (trackedTotalBytes - len).coerceAtLeast(0L)
            }
            urlToHash.entries.removeIf { it.value == hash }
          }
        }
      }
      if (changed) persistIndexLocked(dir)
    }
  }

  fun totalBytes(context: Context): Long {
    init(context)
    val dir = rootDir ?: return 0L
    return runCatching {
      dir.listFiles()?.filter { it.isFile && it.name.endsWith(".jpg") }?.sumOf { it.length() } ?: 0L
    }.getOrDefault(0L)
  }

  fun clearAll(context: Context) {
    init(context)
    val dir = rootDir ?: return
    synchronized(lock) {
      dir.listFiles()?.forEach { runCatching { it.delete() } }
      refs.clear()
      urlToHash.clear()
      trackedTotalBytes = 0L
    }
  }

  /** LRU soft-cap trim: evicts oldest cached `.jpg` files above [maxBytes] and updates index. */
  fun trimToMaxBytes(context: Context, maxBytes: Long = softCapBytes): Long {
    init(context)
    val dir = rootDir ?: return 0L
    return synchronized(lock) {
      val trimmed = trimToMaxBytesLocked(dir, maxBytes)
      if (trimmed > 0L) persistIndexLocked(dir)
      trimmed
    }
  }

  private fun trimToMaxBytesLocked(dir: File, maxBytes: Long): Long {
    val files =
      dir.listFiles()?.filter { it.isFile && it.name.endsWith(".jpg") } ?: return 0L
    var total = files.sumOf { it.length() }
    if (total <= maxBytes) {
      trackedTotalBytes = total
      return 0L
    }
    var freed = 0L
    // Prefer oldest files first while keeping ref index consistent.
    for (file in files.sortedBy { it.lastModified() }) {
      if (total <= maxBytes) break
      val len = file.length()
      val hash = file.name.removeSuffix(".jpg")
      if (runCatching { file.delete() }.getOrDefault(false)) {
        total -= len
        freed += len
        refs.remove(hash)
        urlToHash.entries.removeIf { it.value == hash }
      }
    }
    trackedTotalBytes = total
    if (freed > 0L) {
      Timber.tag(TAG).d("Trimmed ${freed / 1024L} KB from OfflineArtworkStore (softCap=${maxBytes / (1024L * 1024L)} MB)")
    }
    return freed
  }

  private fun persistIndexLocked(dir: File) {
    runCatching {
      val root = JSONObject()
      val refsObj = JSONObject()
      refs.forEach { (hash, owners) ->
        refsObj.put(hash, JSONArray(owners.toList()))
      }
      val urlsObj = JSONObject()
      urlToHash.forEach { (url, hash) -> urlsObj.put(url, hash) }
      root.put("refs", refsObj).put("urls", urlsObj)
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(File(dir, INDEX_FILE), root.toString())
    }
  }

  private fun scaleDownIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
    val w = src.width
    val h = src.height
    if (w <= maxDim && h <= maxDim) return src
    val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
    val nw = (w * ratio).toInt().coerceAtLeast(1)
    val nh = (h * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(src, nw, nh, true)
  }

  /**
   * Coil interceptor serving pinned `filesDir/artwork_offline/` files immediately so artwork
   * loads instantaneously offline even if Android cleared `cacheDir/coil/`.
   */
  class OfflineCoilInterceptor(private val context: Context) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
      val req = chain.request
      val rawUrl = req.data as? String
      if (!rawUrl.isNullOrBlank() && (rawUrl.startsWith("http://") || rawUrl.startsWith("https://"))) {
        val localFile = fileForUrl(context, rawUrl)
        if (localFile != null) {
          val localReq =
            req.newBuilder()
              .data(localFile)
              .diskCachePolicy(CachePolicy.DISABLED)
              .build()
          val res = chain.withRequest(localReq).proceed()
          if (res is SuccessResult) return res
        }
      }
      return chain.proceed()
    }
  }
}
