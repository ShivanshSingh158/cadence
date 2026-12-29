package echo.music.iad1tya.echomusic.updater

import android.content.Context
import android.os.Environment
import java.io.File

fun getDownloadedApksDir(context: Context): File {
  return File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "echo_updates")
}

fun getUpdateApkFile(context: Context, version: String): File {
  val safeVersion = version.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "latest" }
  return File(getDownloadedApksDir(context), "cadence-music-v$safeVersion.apk")
}

fun getDownloadedApkCount(context: Context): Int {
  val dir = getDownloadedApksDir(context)
  if (!dir.exists() || !dir.isDirectory) return 0
  return dir
    .listFiles { file ->
      file.isFile &&
        (file.name.endsWith(".apk", ignoreCase = true) ||
          file.name.endsWith(".part", ignoreCase = true))
    }
    ?.size ?: 0
}

fun clearDownloadedApks(context: Context): Boolean {
  val dir = getDownloadedApksDir(context)
  if (!dir.exists() || !dir.isDirectory) return true
  var allDeleted = true
  dir
    .listFiles { file ->
      file.isFile &&
        (file.name.endsWith(".apk", ignoreCase = true) ||
          file.name.endsWith(".part", ignoreCase = true) ||
          file.name.endsWith(".zip", ignoreCase = true) ||
          file.name.endsWith(".bak", ignoreCase = true) ||
          file.name.endsWith(".cadpat", ignoreCase = true))
    }
    ?.forEach { file ->
      if (!file.delete()) {
        allDeleted = false
      }
    }
  return allDeleted
}

fun deleteUpdatePartsForVersion(context: Context, version: String) {
  val dir = getDownloadedApksDir(context)
  if (!dir.exists() || !dir.isDirectory) return
  val baseName = getUpdateApkFile(context, version).name
  val targets =
    setOf(
      "$baseName.part",
      "$baseName.cadpat.part",
      "$baseName.patchout.part",
      "$baseName.extract.part",
      "cadence-music-v${version.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "latest" }}.zip.part",
    )
  dir.listFiles()?.forEach { file ->
    if (file.isFile && file.name in targets) {
      runCatching { file.delete() }
    }
  }
}

fun hasResumableUpdatePart(context: Context, version: String): Boolean {
  val dir = getDownloadedApksDir(context)
  if (!dir.exists() || !dir.isDirectory) return false
  val baseName = getUpdateApkFile(context, version).name
  return listOf(
    File(dir, "$baseName.part"),
    File(dir, "$baseName.cadpat.part"),
  ).any { it.exists() && it.length() > 0L }
}

fun autoClearOldApks(context: Context, keepFileName: String? = null) {
  val dir = getDownloadedApksDir(context)
  if (!dir.exists() || !dir.isDirectory) return
  val oneDayAgo = System.currentTimeMillis() - (24L * 60L * 60L * 1000L)
  val keepPrefixes =
    if (keepFileName != null) {
      setOf(
        keepFileName,
        "$keepFileName.part",
        "$keepFileName.cadpat.part",
        "$keepFileName.patchout.part",
        "$keepFileName.extract.part",
        "$keepFileName.bak",
      )
    } else {
      emptySet()
    }
  dir
    .listFiles { file ->
      if (!file.isFile || file.name in keepPrefixes) return@listFiles false
      val isPart = file.name.endsWith(".part", ignoreCase = true)
      val isZip = file.name.endsWith(".zip", ignoreCase = true)
      val isApk = file.name.endsWith(".apk", ignoreCase = true)
      val isStale = file.lastModified() < oneDayAgo
      // Never delete active partial downloads (< 24h old) — protects ongoing silent/manual downloads
      (isPart && isStale) || (isZip && isStale) || (isApk && isStale)
    }
    ?.forEach { it.delete() }
}

/** Deletes leftover update APKs on cold start once they are older than or equal to the installed build. */
fun cleanupInstalledUpdateApks(context: Context) {
  val dir = getDownloadedApksDir(context)
  if (!dir.exists() || !dir.isDirectory) return
  val installedCode = echo.music.iad1tya.BuildConfig.VERSION_CODE.toLong()
  val oneDayAgo = System.currentTimeMillis() - (24L * 60L * 60L * 1000L)
  val pm = context.packageManager
  dir.listFiles()?.forEach { file ->
    if (!file.isFile) return@forEach
    when {
      file.name.endsWith(".part", ignoreCase = true) ||
        file.name.endsWith(".zip", ignoreCase = true) ||
        file.name.endsWith(".bak", ignoreCase = true) ||
        file.name.endsWith(".cadpat", ignoreCase = true) -> {
        if (file.lastModified() < oneDayAgo) file.delete()
      }
      file.name.endsWith(".apk", ignoreCase = true) -> {
        val archiveCode =
          runCatching {
            val info = pm.getPackageArchiveInfo(file.absolutePath, 0)
            if (info == null || info.packageName != context.packageName) {
              -1L
            } else {
              androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)
            }
          }.getOrDefault(-1L)
        if (archiveCode <= installedCode) {
          file.delete()
        }
      }
    }
  }
}
