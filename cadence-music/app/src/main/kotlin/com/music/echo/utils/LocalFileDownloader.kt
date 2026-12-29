package echo.music.iad1tya.utils

import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.documentfile.provider.DocumentFile
import echo.music.iad1tya.net.CadenceHttpClient
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import timber.log.Timber

object LocalFileDownloader {
  private val nextNotificationId = AtomicInteger(9200)
  private val client by lazy {
    CadenceHttpClient.base
      .newBuilder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      // Preserve unlimited total call time for large downloads (base enforces 20s).
      .callTimeout(0, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
  }

  suspend fun download(
    context: Context,
    url: String,
    destinationDirUriString: String,
    fileName: String,
    mimeType: String,
    userAgent: String? = null,
  ) =
    withContext(Dispatchers.IO) {
      val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val channelId = echo.music.iad1tya.playback.CadenceNotificationChannels.DOWNLOADS
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
        echo.music.iad1tya.playback.CadenceNotificationChannels.init(context)
      }
      val notificationId = nextNotificationId.getAndIncrement()
      val tempStage = File(context.cacheDir, "local_dl_${notificationId}.part")
      var createdDestFile: DocumentFile? = null

      try {
        val destinationUri = Uri.parse(destinationDirUriString)
        val dir = DocumentFile.fromTreeUri(context, destinationUri)

        if (dir == null || !dir.isDirectory || !dir.canWrite()) {
          withContext(Dispatchers.Main) {
            Toast.makeText(
                context,
                "Cannot write to selected destination. Please choose a valid directory.",
                Toast.LENGTH_LONG,
              )
              .show()
          }
          return@withContext
        }

        withContext(Dispatchers.Main) {
          Toast.makeText(context, "Downloading $fileName...", Toast.LENGTH_SHORT).show()
        }

        val notificationBuilder =
          NotificationCompat.Builder(context, channelId)
            .setContentTitle(fileName)
            .setContentText("Downloading...")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setProgress(100, 0, true)

        notificationManager.notify(notificationId, notificationBuilder.build())

        val requestBuilder =
          Request.Builder()
            .url(url)
            .header("Accept-Encoding", "identity")
        if (userAgent != null) {
          requestBuilder.header("User-Agent", userAgent)
        }
        client.newCall(requestBuilder.build()).execute().use { response ->
          if (!response.isSuccessful) {
            withContext(Dispatchers.Main) {
              Toast.makeText(context, "Download failed: ${response.code}", Toast.LENGTH_SHORT).show()
            }
            notificationManager.cancel(notificationId)
            return@withContext
          }

          val body = response.body
          val contentLength = body.contentLength()
          val availableCache =
            runCatching { StatFs(context.cacheDir.path).availableBytes }.getOrDefault(Long.MAX_VALUE)
          val needed = (if (contentLength > 0L) contentLength else 0L) + (16L * 1024L * 1024L)
          if (availableCache < needed) {
            throw java.io.IOException("Insufficient storage space to download file.")
          }

          body.byteStream().use { input ->
            FileOutputStream(tempStage, false).use { output ->
              val buffer = ByteArray(16 * 1024)
              var bytesRead: Int
              var totalBytesRead = 0L
              var lastUpdate = 0L
              while (input.read(buffer).also { bytesRead = it } != -1) {
                output.write(buffer, 0, bytesRead)
                totalBytesRead += bytesRead
                val currentTime = System.currentTimeMillis()
                if (contentLength > 0 && currentTime - lastUpdate > 800) {
                  val progress = ((totalBytesRead * 100) / contentLength).toInt().coerceIn(0, 100)
                  notificationBuilder
                    .setProgress(100, progress, false)
                    .setContentText("Downloading ($progress%)")
                  notificationManager.notify(notificationId, notificationBuilder.build())
                  lastUpdate = currentTime
                }
              }
              output.flush()
              runCatching { output.fd.sync() }
              if (contentLength > 0L && totalBytesRead != contentLength) {
                throw java.io.IOException("Download ended early ($totalBytesRead / $contentLength bytes).")
              }
            }
          }
        }

        // Write verified staged file into SAF destination only AFTER download completed 100%.
        val existingFile = dir.findFile(fileName)
        if (existingFile != null) existingFile.delete()
        val destFile = dir.createFile(mimeType, fileName)
        if (destFile == null) {
          throw java.io.IOException("Failed to create destination file.")
        }
        createdDestFile = destFile
        val destStream =
          context.contentResolver.openOutputStream(destFile.uri, "wt")
            ?: throw java.io.IOException("Destination stream unavailable.")
        destStream.use { out ->
          tempStage.inputStream().use { input -> input.copyTo(out) }
          out.flush()
        }

        withContext(Dispatchers.Main) {
          Toast.makeText(context, "Download completed: $fileName", Toast.LENGTH_SHORT).show()
        }

        notificationBuilder
          .setContentText("Download complete")
          .setProgress(0, 0, false)
          .setOngoing(false)
          .setSmallIcon(android.R.drawable.stat_sys_download_done)
        notificationManager.notify(notificationId, notificationBuilder.build())
      } catch (e: Exception) {
        Timber.e(e, "Error downloading local file")
        runCatching { createdDestFile?.delete() }
        withContext(Dispatchers.Main) {
          Toast.makeText(context, "Download error: ${e.message}", Toast.LENGTH_LONG).show()
        }
        notificationManager.cancel(notificationId)
      } finally {
        runCatching { tempStage.delete() }
      }
    }
}
