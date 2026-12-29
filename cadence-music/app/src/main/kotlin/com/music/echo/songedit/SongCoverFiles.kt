package com.music.echo.songedit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Copies user-picked cover images into app-private storage so photo picker URI expiration never
 * breaks custom song artwork.
 */
object SongCoverFiles {
  private const val FOLDER = "song_covers"
  private const val SIZE = 1200
  private const val MAX_CACHE_BYTES = 64L * 1024L * 1024L
  private const val MAX_COVER_FILES = 200

  suspend fun save(context: Context, songId: String, picked: Uri): String? =
    withContext(Dispatchers.IO) {
      var decoded: Bitmap? = null
      var cropped: Bitmap? = null
      try {
        val request =
          ImageRequest.Builder(context)
            .data(picked)
            .size(SIZE, SIZE)
            .scale(Scale.FILL)
            .allowHardware(false)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .build()
        decoded = context.imageLoader.execute(request).image?.toBitmap() ?: return@withContext null
        cropped = centerCropSquare(decoded)
        val dir = folder(context)
        val file = File(dir, "${safe(songId)}.${System.currentTimeMillis()}.webp")
        write(cropped, file)
        enforceDiskCap(dir, keepName = file.name)
        Uri.fromFile(file).toString()
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        null
      } finally {
        if (cropped != null && cropped !== decoded && !cropped.isRecycled) {
          cropped.recycle()
        }
        if (decoded != null && !decoded.isRecycled) {
          decoded.recycle()
        }
      }
    }

  fun deleteStale(context: Context, songId: String, keepUrl: String?) {
    val keep = keepUrl?.substringAfterLast('/')
    val prefix = "${safe(songId)}."
    folder(context).listFiles()?.forEach { file ->
      if (file.name.startsWith(prefix) && file.name != keep) file.delete()
    }
  }

  fun pruneOrphans(context: Context, referencedUrls: Set<String>) {
    val keepNames = referencedUrls.mapNotNullTo(HashSet()) { it.substringAfterLast('/').takeIf(String::isNotBlank) }
    val dir = folder(context)
    dir.listFiles()?.forEach { file ->
      if (file.isFile && file.name !in keepNames) {
        file.delete()
      }
    }
    enforceDiskCap(dir, keepName = null)
  }

  private fun enforceDiskCap(dir: File, keepName: String?) {
    val files = dir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() } ?: return
    var totalBytes = 0L
    files.forEachIndexed { index, file ->
      val keep = file.name == keepName
      totalBytes += file.length()
      if (!keep && (index >= MAX_COVER_FILES || totalBytes > MAX_CACHE_BYTES)) {
        totalBytes -= file.length()
        file.delete()
      }
    }
  }

  private fun folder(context: Context) = File(context.filesDir, FOLDER).apply { mkdirs() }

  private fun safe(songId: String) = songId.replace(Regex("[^A-Za-z0-9_-]"), "_")

  @Suppress("DEPRECATION")
  private fun write(bitmap: Bitmap, file: File) {
    val format =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
      else Bitmap.CompressFormat.WEBP
    file.outputStream().buffered().use { bitmap.compress(format, 92, it) }
  }

  private fun centerCropSquare(src: Bitmap): Bitmap {
    val side = minOf(src.width, src.height)
    val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    Canvas(out).drawBitmap(
      src,
      Rect(
        (src.width - side) / 2,
        (src.height - side) / 2,
        (src.width + side) / 2,
        (src.height + side) / 2,
      ),
      Rect(0, 0, SIZE, SIZE),
      Paint(Paint.FILTER_BITMAP_FLAG),
    )
    return out
  }
}
