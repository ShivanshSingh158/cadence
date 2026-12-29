package echo.music.iad1tya.storage

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import echo.music.iad1tya.db.ALL_MIGRATIONS
import echo.music.iad1tya.db.InternalDatabase
import echo.music.iad1tya.viewmodels.BackupRestoreViewModel
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class StorageSafetyAuditTest {

  @Test
  fun recoverInterruptedRestoreRestoresDatabaseFromBackup() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = context.getDatabasePath(InternalDatabase.DB_NAME)
    dbFile.parentFile?.mkdirs()
    val bakDb = File(dbFile.parentFile, "${dbFile.name}.restore_bak")
    val tmpDb = File(dbFile.parentFile, "${dbFile.name}.restore_tmp")
    dbFile.delete()
    bakDb.writeText("ORIGINAL_DB_BYTES")
    tmpDb.writeText("PARTIAL_TMP_BYTES")

    BackupRestoreViewModel.recoverInterruptedRestoreIfNeeded(context)

    assertTrue("Original DB should be recovered from .restore_bak", dbFile.exists())
    assertEquals("ORIGINAL_DB_BYTES", dbFile.readText())
    assertFalse("Temp file should be cleaned after recovery", tmpDb.exists())
  }

  @Test
  fun manualMigrationsInclude54To55WithoutDuplicates() {
    val pairs = ALL_MIGRATIONS.map { it.startVersion to it.endVersion }
    assertTrue("ALL_MIGRATIONS must include 54->55", (54 to 55) in pairs)
    assertEquals("ALL_MIGRATIONS must not contain duplicate pairs", pairs.size, pairs.toSet().size)
  }

  @Test
  fun dataStoreProtobufValidatorAcceptsValidEntryAndRejectsGarbage() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val validFile = File(context.cacheDir, "valid_prefs.pb")
    val entry =
      com.google.protobuf.ByteString.copyFrom(
        byteArrayOf(0x0A, 0x03, 'f'.code.toByte(), 'o'.code.toByte(), 'o'.code.toByte(), 0x12, 0x02, 0x08, 0x01),
      )
    val bytes = byteArrayOf(0x0A, entry.size().toByte()) + entry.toByteArray()
    validFile.writeBytes(bytes)
    assertTrue(BackupRestoreViewModel.isValidDataStoreProtobuf(validFile))

    val corruptFile = File(context.cacheDir, "corrupt_prefs.pb")
    corruptFile.writeText("NOT_A_VALID_PROTOBUF_FILE")
    assertFalse(BackupRestoreViewModel.isValidDataStoreProtobuf(corruptFile))

    validFile.delete()
    corruptFile.delete()
  }
}
