package echo.music.iad1tya.viewmodels

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import echo.music.iad1tya.MainActivity
import echo.music.iad1tya.R
import echo.music.iad1tya.db.InternalDatabase
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.db.entities.SongEntity
import echo.music.iad1tya.extensions.div
import echo.music.iad1tya.extensions.tryOrNull
import echo.music.iad1tya.extensions.zipInputStream
import echo.music.iad1tya.extensions.zipOutputStream
import echo.music.iad1tya.playback.MusicService
import echo.music.iad1tya.playback.MusicService.Companion.PERSISTENT_QUEUE_FILE
import echo.music.iad1tya.utils.reportException
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import javax.inject.Inject
import kotlin.system.exitProcess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import timber.log.Timber

data class CsvImportState(
  val previewRows: List<List<String>> = emptyList(),
  val artistColumnIndex: Int = 0,
  val titleColumnIndex: Int = 1,
  val urlColumnIndex: Int = -1,
  val hasHeader: Boolean = true,
)

data class ConvertedSongLog(
  val title: String,
  val artists: String,
)

@HiltViewModel
class BackupRestoreViewModel
@Inject
constructor(
  val database: MusicDatabase,
) : ViewModel() {

  suspend fun backup(context: Context, uri: Uri, includeAccounts: Boolean = true) =
    withContext(Dispatchers.IO) {
      runCatching {
        val rawStream =
          context.applicationContext.contentResolver.openOutputStream(uri)
            ?: error("Storage provider returned no writable stream.")
        rawStream.use {
          it.buffered().zipOutputStream().use { outputStream ->
            // DataStore (settings.preferences_pb) holds app settings plus synced account
            // credentials/tokens so restoring a backup brings logins back automatically.
            if (includeAccounts) {
              val settingsFile = context.filesDir / "datastore" / SETTINGS_FILENAME
              if (settingsFile.exists() && settingsFile.isFile) {
                settingsFile.inputStream().buffered().use { inputStream ->
                  outputStream.putNextEntry(ZipEntry(SETTINGS_FILENAME))
                  inputStream.copyTo(outputStream)
                }
              }
            }
            val snapshotFile = java.io.File(context.cacheDir, "backup_snapshot_${System.currentTimeMillis()}.db")
            try {
              val wroteVacuum =
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                  runCatching {
                    val escaped = snapshotFile.absolutePath.replace("'", "''")
                    database.openHelper.writableDatabase.execSQL("VACUUM INTO '$escaped'")
                    snapshotFile.isFile && snapshotFile.length() > 0L
                  }.getOrDefault(false)
                } else {
                  false
                }
              val sourceDbFile =
                if (wroteVacuum) {
                  snapshotFile
                } else {
                  var checkpointed = false
                  repeat(3) {
                    if (!checkpointed) {
                      val busy =
                        runCatching {
                          database.openHelper.writableDatabase
                            .query("PRAGMA wal_checkpoint(TRUNCATE)")
                            .use { c -> if (c.moveToFirst()) c.getInt(0) else 1 }
                        }.getOrDefault(1)
                      if (busy == 0) checkpointed = true
                      else delay(150L)
                    }
                  }
                  if (!checkpointed) database.checkpoint()
                  java.io.File(database.openHelper.writableDatabase.path)
                }
              FileInputStream(sourceDbFile).use { inputStream ->
                outputStream.putNextEntry(ZipEntry(InternalDatabase.DB_NAME))
                inputStream.copyTo(outputStream)
              }
            } finally {
              runCatching { snapshotFile.delete() }
            }
            // Include non-secret library prefs (pins, recency, podcast lists, pending sync queue).
            val sharedPrefsDir = java.io.File(context.applicationInfo.dataDir, "shared_prefs")
            sharedPrefsDir.listFiles()?.forEach { prefFile ->
              if (prefFile.isFile && isAllowedBackupPref(prefFile.name)) {
                FileInputStream(prefFile).buffered().use { inputStream ->
                  outputStream.putNextEntry(ZipEntry("shared_prefs/${prefFile.name}"))
                  inputStream.copyTo(outputStream)
                }
              }
            }
          }
        }
      }
        .onSuccess {
          withContext(Dispatchers.Main) {
            Toast.makeText(context, R.string.backup_create_success, Toast.LENGTH_SHORT).show()
          }
        }
        .onFailure {
          reportException(it)
          echo.music.iad1tya.utils.DiagnosticReportClient.autoReportEvent(
            context = context,
            kind = echo.music.iad1tya.utils.DiagnosticKind.BACKUP_ERROR,
            category = echo.music.iad1tya.utils.DiagnosticCategory.STORAGE,
            throwable = it,
            summary = "Backup export failed",
          )
          withContext(Dispatchers.Main) {
            Toast.makeText(context, R.string.backup_create_failed, Toast.LENGTH_SHORT).show()
          }
        }
    }

  suspend fun restore(context: Context, uri: Uri) =
    withContext(Dispatchers.IO) {
      val appCtx = context.applicationContext
      val pendingDir = java.io.File(appCtx.filesDir, PENDING_RESTORE_DIR)
      runCatching {
        Timber.tag("RESTORE").i("Staging restore from URI: $uri")
        if (pendingDir.exists()) pendingDir.deleteRecursively()
        if (!pendingDir.mkdirs()) {
          error("Could not create staging directory for restore")
        }

        val currentDbVersion = database.openHelper.writableDatabase.version
        var foundAny = false
        var totalExtractedBytes = 0L

        fun copyEntryCapped(
          input: java.io.InputStream,
          target: java.io.File,
        ): Long {
          var entryBytes = 0L
          val buf = ByteArray(64 * 1024)
          FileOutputStream(target).buffered().use { out ->
            while (true) {
              val read = input.read(buf)
              if (read < 0) break
              entryBytes += read
              totalExtractedBytes += read
              if (entryBytes > MAX_BACKUP_ENTRY_BYTES || totalExtractedBytes > MAX_BACKUP_TOTAL_BYTES) {
                error("Backup archive exceeds safe size limit.")
              }
              out.write(buf, 0, read)
            }
          }
          return entryBytes
        }

        val freeBytes =
          runCatching { android.os.StatFs(pendingDir.path).availableBytes }
            .getOrDefault(Long.MAX_VALUE)
        if (freeBytes < 64L * 1024L * 1024L) {
          error("Not enough free storage space to restore backup (need at least 64 MB).")
        }

        appCtx.contentResolver.openInputStream(uri)?.use { raw ->
          raw.zipInputStream().use { inputStream ->
            var entry = tryOrNull { inputStream.nextEntry }
            while (entry != null) {
              Timber.tag("RESTORE").i("Found zip entry: ${entry.name}")
              when (entry.name) {
                SETTINGS_FILENAME -> {
                  Timber.tag("RESTORE").i("Staging settings datastore")
                  val target = java.io.File(pendingDir, SETTINGS_FILENAME)
                  val written = copyEntryCapped(inputStream, target)
                  if (written > 0L) {
                    val protoOk = isValidDataStoreProtobuf(target)
                    if (!protoOk) {
                      pendingDir.deleteRecursively()
                      withContext(Dispatchers.Main) {
                        Toast.makeText(
                            appCtx,
                            appCtx.getString(R.string.restore_failed) +
                              ": Backup settings file is corrupted.",
                            Toast.LENGTH_LONG,
                          )
                          .show()
                      }
                      return@withContext
                    }
                    foundAny = true
                  } else {
                    target.delete()
                  }
                }
                InternalDatabase.DB_NAME -> {
                  Timber.tag("RESTORE").i("Staging DB (entry = ${entry.name})")
                  val stagedDb = java.io.File(pendingDir, InternalDatabase.DB_NAME)
                  copyEntryCapped(inputStream, stagedDb)

                  val header = ByteArray(16)
                  val bytesRead =
                    runCatching {
                      java.io.RandomAccessFile(stagedDb, "r").use { raf ->
                        val read = raf.read(header)
                        read
                      }
                    }.getOrDefault(0)
                  val isValidSqlite =
                    bytesRead == 16 &&
                      String(header, Charsets.US_ASCII) == SQLITE_MAGIC_HEADER
                  if (!isValidSqlite) {
                    Timber.tag("RESTORE").e("Staged DB failed SQLite magic header check")
                    pendingDir.deleteRecursively()
                    withContext(Dispatchers.Main) {
                      Toast.makeText(
                          appCtx,
                          appCtx.getString(R.string.restore_failed) +
                            ": Backup database file is corrupted.",
                          Toast.LENGTH_LONG,
                        )
                        .show()
                    }
                    return@withContext
                  }

                  var backupVersion = 0
                  runCatching {
                    java.io.RandomAccessFile(stagedDb, "r").use { raf ->
                      raf.seek(60)
                      backupVersion = raf.readInt()
                    }
                  }
                  if (backupVersion <= 0) {
                    Timber.tag("RESTORE").e("Invalid backup schema version ($backupVersion)")
                    pendingDir.deleteRecursively()
                    withContext(Dispatchers.Main) {
                      Toast.makeText(
                          appCtx,
                          appCtx.getString(R.string.restore_failed) +
                            ": Backup database schema version is invalid.",
                          Toast.LENGTH_LONG,
                        )
                        .show()
                    }
                    return@withContext
                  }
                  if (backupVersion > currentDbVersion) {
                    Timber.tag("RESTORE")
                      .e("Backup version ($backupVersion) > current version ($currentDbVersion)")
                    pendingDir.deleteRecursively()
                    withContext(Dispatchers.Main) {
                      Toast.makeText(
                          appCtx,
                          appCtx.getString(R.string.restore_failed) +
                            ": Backup is from a newer app version.",
                          Toast.LENGTH_LONG,
                        )
                        .show()
                    }
                    return@withContext
                  }
                  val integrityOk =
                    runCatching {
                      android.database.sqlite.SQLiteDatabase.openDatabase(
                        stagedDb.path,
                        null,
                        android.database.sqlite.SQLiteDatabase.OPEN_READONLY,
                      ).use { db ->
                        db.rawQuery("PRAGMA quick_check", null).use { cursor ->
                          cursor.moveToFirst() && cursor.getString(0).equals("ok", ignoreCase = true)
                        }
                      }
                    }.getOrDefault(false)
                  if (!integrityOk) {
                    Timber.tag("RESTORE").e("Staged DB failed PRAGMA quick_check")
                    pendingDir.deleteRecursively()
                    withContext(Dispatchers.Main) {
                      Toast.makeText(
                          appCtx,
                          appCtx.getString(R.string.restore_failed) +
                            ": Backup database integrity check failed.",
                          Toast.LENGTH_LONG,
                        )
                        .show()
                    }
                    return@withContext
                  }
                  foundAny = true
                }
                else -> {
                  val allowedPrefName =
                    entry.name
                      .removePrefix("shared_prefs/")
                      .takeIf {
                        entry.name.startsWith("shared_prefs/") && isAllowedBackupPref(it)
                      }
                  if (allowedPrefName != null) {
                    Timber.tag("RESTORE").i("Staging library pref: $allowedPrefName")
                    val stagedPrefsDir =
                      java.io.File(pendingDir, "shared_prefs").apply { mkdirs() }
                    val target = java.io.File(stagedPrefsDir, allowedPrefName)
                    copyEntryCapped(inputStream, target)
                    foundAny = true
                  } else {
                    Timber.tag("RESTORE").i("Skipping unexpected entry: ${entry.name}")
                  }
                }
              }
              entry = tryOrNull { inputStream.nextEntry }
            }
          }
        } ?: error("Could not open backup file")

        if (!foundAny) {
          pendingDir.deleteRecursively()
          withContext(Dispatchers.Main) {
            Toast.makeText(
                appCtx,
                appCtx.getString(R.string.restore_failed) + ": No valid Cadence backup data found.",
                Toast.LENGTH_LONG,
              )
              .show()
          }
          return@withContext
        }

        // Write ready marker ONLY after the entire archive has been validated and staged.
        // App.onCreate() swaps these files BEFORE Room, DataStore, or Hilt open them,
        // completely eliminating IllegalStateException("Database is closed").
        java.io.File(pendingDir, PENDING_RESTORE_READY_FILE).writeText(System.currentTimeMillis().toString())
        Timber.tag("RESTORE").i("Backup staged cleanly — restarting to apply before DB opens")

        withContext(Dispatchers.Main) {
          Toast.makeText(appCtx, "Restoring backup…", Toast.LENGTH_SHORT).show()
          runCatching { appCtx.stopService(Intent(appCtx, MusicService::class.java)) }
          appCtx.filesDir.resolve(PERSISTENT_QUEUE_FILE).delete()
          val restartIntent =
            (appCtx.packageManager.getLaunchIntentForPackage(appCtx.packageName)
                ?: Intent(appCtx, MainActivity::class.java))
              .apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
              }
          appCtx.startActivity(restartIntent)
          exitProcess(0)
        }
      }
        .onFailure {
          pendingDir.deleteRecursively()
          reportException(it)
          Timber.tag("RESTORE").e(it, "Backup restore failed")
          echo.music.iad1tya.utils.DiagnosticReportClient.autoReportEvent(
            context = context,
            kind = echo.music.iad1tya.utils.DiagnosticKind.BACKUP_ERROR,
            category = echo.music.iad1tya.utils.DiagnosticCategory.STORAGE,
            throwable = it,
            summary = "Backup restore failed",
          )
          withContext(Dispatchers.Main) {
            Toast.makeText(
                appCtx,
                appCtx.getString(R.string.restore_failed),
                Toast.LENGTH_SHORT,
              )
              .show()
          }
        }
    }

  suspend fun previewCsvFile(context: Context, uri: Uri): CsvImportState =
    withContext(Dispatchers.IO) {
      var csvState = CsvImportState()
      runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
          stream.bufferedReader().useLines { linesSeq ->
            val rowsToPreviewRaw = linesSeq.take(6).toList()
            val previewRows = rowsToPreviewRaw.map { parseCsvLine(it) }
            val hasHeader = rowsToPreviewRaw.isNotEmpty() && rowsToPreviewRaw[0].contains(",")
            csvState =
              CsvImportState(
                previewRows = previewRows,
                hasHeader = hasHeader,
              )
          }
        }
      }
        .onFailure {
          reportException(it)
          echo.music.iad1tya.utils.DiagnosticReportClient.autoReportEvent(
            context = context,
            kind = echo.music.iad1tya.utils.DiagnosticKind.BACKUP_ERROR,
            category = echo.music.iad1tya.utils.DiagnosticCategory.STORAGE,
            throwable = it,
            summary = "Backup export failed",
          )
          withContext(Dispatchers.Main) {
            Toast.makeText(context, "Failed to preview CSV file", Toast.LENGTH_SHORT).show()
          }
        }
      csvState
    }

  suspend fun importPlaylistFromCsv(
    context: Context,
    uri: Uri,
    columnMapping: CsvImportState,
    onProgress: (Int) -> Unit = {},
    onLogUpdate: (List<ConvertedSongLog>) -> Unit = {},
  ): ArrayList<Song> =
    withContext(Dispatchers.IO) {
      val songs = arrayListOf<Song>()
      val recentLogs = mutableListOf<ConvertedSongLog>()

      runCatching {
        val startIndex = if (columnMapping.hasHeader) 1 else 0
        context.contentResolver.openInputStream(uri)?.use { stream ->
          val dataLines =
            stream.bufferedReader().useLines { linesSeq ->
              linesSeq.drop(startIndex).toList()
            }
          val linesToProcess = dataLines.size

          dataLines.forEachIndexed { index, line ->
              val parts = parseCsvLine(line)

              if (parts.isNotEmpty()) {
                if (
                  columnMapping.artistColumnIndex < parts.size &&
                    columnMapping.titleColumnIndex < parts.size
                ) {
                  val title = parts[columnMapping.titleColumnIndex].trim()
                  val artistStr = parts[columnMapping.artistColumnIndex].trim()
                  val url =
                    if (
                      columnMapping.urlColumnIndex >= 0 && columnMapping.urlColumnIndex < parts.size
                    ) {
                      parts[columnMapping.urlColumnIndex].trim()
                    } else {
                      ""
                    }

                  if (title.isNotEmpty() && artistStr.isNotEmpty()) {
                    val artists =
                      artistStr
                        .split(";", ",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .map { ArtistEntity(id = "", name = it) }

                    val mockSong =
                      Song(
                        song =
                          SongEntity(
                            id = "",
                            title = title,
                          ),
                        artists = artists,
                      )
                    songs.add(mockSong)

                    val logEntry =
                      ConvertedSongLog(
                        title = title,
                        artists = artists.joinToString(", ") { it.name },
                      )
                    recentLogs.add(0, logEntry)
                    if (recentLogs.size > 3) {
                      recentLogs.removeAt(recentLogs.size - 1)
                    }
                  }
                }
              }

              if (linesToProcess > 0) {
                if (index % 50 == 0 || index == linesToProcess - 1) {
                  val progress = ((index + 1) * 100) / linesToProcess
                  val currentLogs = recentLogs.toList()
                  withContext(Dispatchers.Main) {
                    onLogUpdate(currentLogs)
                    onProgress(progress.coerceIn(0, 99))
                  }
                }
              }
            }
        }
      }
        .onFailure {
          reportException(it)
          Timber.tag("CSV_IMPORT").e(it, "CSV import failed")
          withContext(Dispatchers.Main) {
            Toast.makeText(context, "Failed to import CSV file", Toast.LENGTH_SHORT).show()
          }
        }

      withContext(Dispatchers.Main) {
        if (songs.isEmpty()) {
          Toast.makeText(
              context,
              "No songs found. Invalid file, or perhaps no song matches were found.",
              Toast.LENGTH_SHORT,
            )
            .show()
        }
      }

      songs
    }

  suspend fun importPlaylistFromCsv(context: Context, uri: Uri): ArrayList<Song> {
    return importPlaylistFromCsv(context, uri, CsvImportState())
  }

  private fun parseCsvLine(line: String): List<String> {
    val result = mutableListOf<String>()
    var current = StringBuilder()
    var inQuotes = false

    for (char in line) {
      when {
        char == '"' -> inQuotes = !inQuotes
        char == ',' && !inQuotes -> {
          result.add(current.toString())
          current = StringBuilder()
        }
        else -> current.append(char)
      }
    }
    result.add(current.toString())
    return result.map { it.trim().trim('"') }
  }

  suspend fun loadM3UOnline(
    context: Context,
    uri: Uri,
  ): ArrayList<Song> =
    withContext(Dispatchers.IO) {
      val songs = ArrayList<Song>()

      runCatching {
        context.applicationContext.contentResolver.openInputStream(uri)?.use { stream ->
          stream.bufferedReader().useLines { linesSeq ->
            val lines = linesSeq.iterator()
            if (lines.hasNext() && lines.next().startsWith("#EXTM3U")) {
              while (lines.hasNext()) {
                val rawLine = lines.next()
                if (rawLine.startsWith("#EXTINF:")) {
                  val artists =
                    rawLine
                      .substringAfter("#EXTINF:")
                      .substringAfter(',')
                      .substringBefore(" - ")
                      .split(';')
                  val title =
                    rawLine.substringAfter("#EXTINF:").substringAfter(',').substringAfter(" - ")

                  val mockSong =
                    Song(
                      song =
                        SongEntity(
                          id = "",
                          title = title,
                        ),
                      artists = artists.map { ArtistEntity("", it) },
                    )
                  songs.add(mockSong)
                }
              }
            }
          }
        }
      }

      withContext(Dispatchers.Main) {
        if (songs.isEmpty()) {
          Toast.makeText(
              context,
              "No songs found. Invalid file, or perhaps no song matches were found.",
              Toast.LENGTH_SHORT,
            )
            .show()
        }
      }

      songs
    }

  companion object {
    const val SETTINGS_FILENAME = "settings.preferences_pb"
    const val PENDING_RESTORE_DIR = "pending_restore"
    const val PENDING_RESTORE_READY_FILE = ".ready"
    const val RESTORE_FAILED_REASON_FILE = "restore_failed_reason.txt"
    private const val SQLITE_MAGIC_HEADER = "SQLite format 3\u0000"
    private const val MAX_BACKUP_ENTRY_BYTES = 256L * 1024L * 1024L
    private const val MAX_BACKUP_TOTAL_BYTES = 512L * 1024L * 1024L
    private val NON_SECRET_BACKUP_PREFS =
      setOf(
        "cadence_library_activity.xml",
        "recent_search_opened_prefs.xml",
        "podcast_shows.xml",
        "podcast_known_episodes.xml",
        "show_channel_links.xml",
        "saved_podcast_episodes.xml",
        "saved_podcast_episodes_signed_out.xml",
        "podcast_progress.xml",
        "podcast_settings.xml",
        "track_source_overrides.xml",
        "spotify_saved_playlists.xml",
        "spotify_library_meta.xml",
        "library_sync_queue.xml",
        "spotify_sync_retry_queue.xml",
      )

    /** Includes account-scoped `saved_podcast_episodes_*.xml` (including signed_out) while strictly excluding OAuth secrets. */
    private fun isAllowedBackupPref(fileName: String): Boolean {
      if (fileName.contains("video_hub_auth", ignoreCase = true)) return false
      if (fileName in NON_SECRET_BACKUP_PREFS) return true
      return Regex("^saved_podcast_episodes_[a-z0-9_]{3,32}\\.xml$").matches(fileName)
    }

    /**
     * Validates that [file] is a well-formed, non-truncated DataStore `PreferenceMap` protobuf
     * (`map<string, Value> preferences = 1;`) using `protobuf-javalite` without relying on
     * internal DataStore classes.
     */
    internal fun isValidDataStoreProtobuf(file: java.io.File): Boolean =
      runCatching {
        if (!file.isFile || file.length() == 0L) return@runCatching false
        file.inputStream().buffered().use { input ->
          val cis = com.google.protobuf.CodedInputStream.newInstance(input)
          var seenEntries = 0
          while (true) {
            val tag = cis.readTag()
            if (tag == 0) break
            val fieldNumber = tag ushr 3
            val wireType = tag and 0x7
            if (fieldNumber != 1 || wireType != 2) return@runCatching false
            val entryBytes = cis.readByteArray()
            val entryCis = com.google.protobuf.CodedInputStream.newInstance(entryBytes)
            var hasKey = false
            while (true) {
              val entryTag = entryCis.readTag()
              if (entryTag == 0) break
              val ef = entryTag ushr 3
              val ew = entryTag and 0x7
              when (ef) {
                1 -> {
                  if (ew != 2) return@runCatching false
                  entryCis.readString()
                  hasKey = true
                }
                2 -> {
                  if (ew != 2) return@runCatching false
                  val valBytes = entryCis.readByteArray()
                  val valCis = com.google.protobuf.CodedInputStream.newInstance(valBytes)
                  while (true) {
                    val vt = valCis.readTag()
                    if (vt == 0) break
                    if (!valCis.skipField(vt)) return@runCatching false
                  }
                }
                else -> if (!entryCis.skipField(entryTag)) return@runCatching false
              }
            }
            if (!hasKey) return@runCatching false
            seenEntries++
          }
          seenEntries > 0
        }
      }.getOrDefault(false)

    private fun atomicCopy(src: java.io.File, target: java.io.File) {
      target.parentFile?.mkdirs()
      val tmp = java.io.File(target.parentFile, "${target.name}.restore_tmp")
      val bak = java.io.File(target.parentFile, "${target.name}.restore_bak")
      src.inputStream().use { input ->
        FileOutputStream(tmp).use { output ->
          input.copyTo(output)
          output.flush()
          runCatching { output.fd.sync() }
        }
      }
      if (target.exists()) {
        runCatching { bak.delete() }
        if (!echo.music.iad1tya.utils.AtomicFileWriter.moveAtomic(target, bak)) {
          tmp.delete()
          error("Failed to back up existing ${target.name} before restore")
        }
      }
      if (echo.music.iad1tya.utils.AtomicFileWriter.moveAtomic(tmp, target)) {
        runCatching { bak.delete() }
      } else {
        if (bak.exists() && !target.exists()) {
          echo.music.iad1tya.utils.AtomicFileWriter.moveAtomic(bak, target)
        }
        tmp.delete()
        error("Failed to move ${src.name} into place")
      }
    }

    /**
     * Recovers an interrupted startup restore swap before Room/DataStore open.
     * If the process died after moving `song.db` → `song.db.restore_bak` and before promoting
     * `song.db.restore_tmp`, promotes the backup back so the user's library is NEVER lost.
     */
    fun recoverInterruptedRestoreIfNeeded(context: Context) {
      val dbFile = context.getDatabasePath(InternalDatabase.DB_NAME)
      val bakDb = java.io.File(dbFile.parentFile, "${dbFile.name}.restore_bak")
      val tmpDb = java.io.File(dbFile.parentFile, "${dbFile.name}.restore_tmp")
      if (!dbFile.exists() && bakDb.exists()) {
        val restored = echo.music.iad1tya.utils.AtomicFileWriter.moveAtomic(bakDb, dbFile)
        android.util.Log.w("RESTORE", "Recovered interrupted DB swap from .restore_bak (ok=$restored)")
      }
      if (tmpDb.exists() && dbFile.exists()) {
        runCatching { tmpDb.delete() }
      }
      val datastoreDir = java.io.File(context.filesDir, "datastore")
      val settingsFile = java.io.File(datastoreDir, SETTINGS_FILENAME)
      val settingsBak = java.io.File(datastoreDir, "$SETTINGS_FILENAME.restore_bak")
      val settingsTmp = java.io.File(datastoreDir, "$SETTINGS_FILENAME.restore_tmp")
      if (!settingsFile.exists() && settingsBak.exists()) {
        echo.music.iad1tya.utils.AtomicFileWriter.moveAtomic(settingsBak, settingsFile)
      }
      if (settingsTmp.exists() && settingsFile.exists()) {
        runCatching { settingsTmp.delete() }
      }
    }

    /**
     * Applies a staged backup before Hilt, Room, or DataStore initialize in [echo.music.iad1tya.App.onCreate].
     * Uses atomic temp-file + fsync + rename with `.restore_bak` rollback and writes a failure
     * marker on error so MainActivity surfaces the real failure instead of failing silently.
     */
    fun applyPendingRestoreIfNeeded(context: Context) {
      recoverInterruptedRestoreIfNeeded(context)
      val pendingDir = java.io.File(context.filesDir, PENDING_RESTORE_DIR)
      val readyMarker = java.io.File(pendingDir, PENDING_RESTORE_READY_FILE)
      if (!readyMarker.exists()) {
        if (pendingDir.exists()) pendingDir.deleteRecursively()
        return
      }

      try {
        val stagedDb = java.io.File(pendingDir, InternalDatabase.DB_NAME)
        val stagedSettings = java.io.File(pendingDir, SETTINGS_FILENAME)
        val stagedPrefsDir = java.io.File(pendingDir, "shared_prefs")
        val totalStagedBytes =
          (if (stagedDb.exists()) stagedDb.length() else 0L) +
            (if (stagedSettings.exists()) stagedSettings.length() else 0L) +
            (if (stagedPrefsDir.isDirectory) {
              stagedPrefsDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
            } else 0L)
        val dbDir = context.getDatabasePath(InternalDatabase.DB_NAME).parentFile ?: context.filesDir
        dbDir.mkdirs()
        val requiredSwapBytes = (totalStagedBytes * 2L) + (32L * 1024L * 1024L)
        if (dbDir.usableSpace < requiredSwapBytes) {
          error("Insufficient storage space to apply backup safely (need ${requiredSwapBytes / (1024L * 1024L)} MB free).")
        }

        if (stagedDb.exists() && stagedDb.length() > 0L) {
          val dbFile = context.getDatabasePath(InternalDatabase.DB_NAME)
          dbFile.parentFile?.mkdirs()
          // Copy to sibling temp FIRST before touching WAL/SHM/journal so ENOSPC preserves existing DB.
          val tmpDb = java.io.File(dbFile.parentFile, "${dbFile.name}.restore_tmp")
          val bakDb = java.io.File(dbFile.parentFile, "${dbFile.name}.restore_bak")
          stagedDb.inputStream().use { input ->
            FileOutputStream(tmpDb).use { output ->
              input.copyTo(output)
              output.flush()
              runCatching { output.fd.sync() }
            }
          }
          if (dbFile.exists()) {
            runCatching { bakDb.delete() }
            if (!echo.music.iad1tya.utils.AtomicFileWriter.moveAtomic(dbFile, bakDb)) {
              tmpDb.delete()
              error("Failed to safeguard existing database before restore")
            }
          }
          java.io.File(dbFile.path + "-wal").delete()
          java.io.File(dbFile.path + "-shm").delete()
          java.io.File(dbFile.path + "-journal").delete()
          if (echo.music.iad1tya.utils.AtomicFileWriter.moveAtomic(tmpDb, dbFile)) {
            runCatching { bakDb.delete() }
          } else {
            if (bakDb.exists() && !dbFile.exists()) {
              echo.music.iad1tya.utils.AtomicFileWriter.moveAtomic(bakDb, dbFile)
            }
            tmpDb.delete()
            error("Failed replacing database file during restore")
          }
        }

        if (stagedSettings.exists() && stagedSettings.length() > 0L) {
          val datastoreDir = java.io.File(context.filesDir, "datastore").apply { mkdirs() }
          atomicCopy(stagedSettings, java.io.File(datastoreDir, SETTINGS_FILENAME))
          java.io.File(context.filesDir, "clear_export_state").createNewFile()
        }

        if (stagedPrefsDir.exists() && stagedPrefsDir.isDirectory) {
          val targetPrefsDir =
            java.io.File(context.applicationInfo.dataDir, "shared_prefs").apply { mkdirs() }
          stagedPrefsDir.listFiles()?.forEach { src ->
            if (src.isFile && isAllowedBackupPref(src.name)) {
              atomicCopy(src, java.io.File(targetPrefsDir, src.name))
            }
          }
        }
      } catch (e: Exception) {
        android.util.Log.e("RESTORE", "Pending restore failed during startup swap", e)
        runCatching { echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.loadCached(context) }
        echo.music.iad1tya.utils.DiagnosticReportClient.autoReportEvent(
          context = context,
          kind = echo.music.iad1tya.utils.DiagnosticKind.BACKUP_ERROR,
          category = echo.music.iad1tya.utils.DiagnosticCategory.STORAGE,
          throwable = e,
          summary = "Pending restore failed during startup swap",
        )
        runCatching {
          java.io.File(context.filesDir, RESTORE_FAILED_REASON_FILE)
            .writeText(e.message ?: e.javaClass.simpleName)
        }
      } finally {
        pendingDir.deleteRecursively()
      }
    }
  }
}
