package neyustira.housave.data.backup

import neyustira.housave.core.common.AppResult
import neyustira.housave.domain.model.BackupError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupArchiveValidatorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val validSqliteBytes: ByteArray =
        "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII) + ByteArray(64) { index -> index.toByte() }

    @Test
    fun isSafeZipEntryPath_acceptsValidRelativePaths() {
        assertTrue(BackupArchiveValidator.isSafeZipEntryPath("manifest.json"))
        assertTrue(BackupArchiveValidator.isSafeZipEntryPath("housave.db"))
        assertTrue(BackupArchiveValidator.isSafeZipEntryPath("media/items/item-1.webp"))
        assertTrue(BackupArchiveValidator.isSafeZipEntryPath("media/locations/loc-1.webp"))
    }

    @Test
    fun isSafeZipEntryPath_rejectsTraversalAndAbsolutePaths() {
        assertFalse(BackupArchiveValidator.isSafeZipEntryPath(""))
        assertFalse(BackupArchiveValidator.isSafeZipEntryPath("   "))
        assertFalse(BackupArchiveValidator.isSafeZipEntryPath("../escape.db"))
        assertFalse(BackupArchiveValidator.isSafeZipEntryPath("media/../../escape.db"))
        assertFalse(BackupArchiveValidator.isSafeZipEntryPath("/abs.db"))
        assertFalse(BackupArchiveValidator.isSafeZipEntryPath("foo\\..\\..\\bar"))
        assertFalse(BackupArchiveValidator.isSafeZipEntryPath("C:/Windows/system32/cmd.exe"))
        assertFalse(BackupArchiveValidator.isSafeZipEntryPath("media/items/bad\u0000.webp"))
    }

    @Test
    fun isValidSqliteHeader_checksExactMagicBytes() {
        assertTrue(BackupArchiveValidator.isValidSqliteHeader(validSqliteBytes))
        assertFalse(BackupArchiveValidator.isValidSqliteHeader("SQLite format 3".toByteArray()))
        assertFalse(BackupArchiveValidator.isValidSqliteHeader("NOT A SQLITE DB!".toByteArray()))
        assertFalse(BackupArchiveValidator.isValidSqliteHeader(ByteArray(0)))
    }

    @Test
    fun writeAndExtractRoundTrip_preservesDatabaseMediaAndManifest() {
        val dbFile = tempFolder.newFile("source.db").apply { writeBytes(validSqliteBytes) }
        val mediaDir = tempFolder.newFolder("media")
        val itemPhoto = File(mediaDir, "items/photo-1.webp").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3, 4, 5))
        }
        val locationPhoto = File(mediaDir, "locations/loc-1.webp").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(9, 8, 7))
        }

        val zipBytes = ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zip ->
                val manifest = BackupArchiveValidator.writeBackupArchive(
                    zipOutputStream = zip,
                    dbFile = dbFile,
                    mediaDir = mediaDir,
                    itemCount = 12,
                    createdAt = 1_700_000_000_000L
                )
                assertEquals(12, manifest.itemCount)
                assertEquals(2, manifest.mediaFileCount)
                assertEquals(BackupArchiveValidator.computeSha256(dbFile), manifest.dbSha256)
            }
            out.toByteArray()
        }

        val stagingDir = tempFolder.newFolder("staging")
        val result = ZipInputStream(ByteArrayInputStream(zipBytes)).use { zipIn ->
            BackupArchiveValidator.extractAndValidateArchive(zipIn, stagingDir)
        }

        assertTrue(result is AppResult.Success)
        val validated = (result as AppResult.Success).data
        assertTrue(validated.databaseFile.readBytes().contentEquals(validSqliteBytes))
        assertEquals(2, validated.mediaFileCount)
        assertNotNull(validated.mediaDir)
        assertTrue(File(validated.mediaDir, "items/photo-1.webp").readBytes().contentEquals(itemPhoto.readBytes()))
        assertTrue(File(validated.mediaDir, "locations/loc-1.webp").readBytes().contentEquals(locationPhoto.readBytes()))
        assertEquals(12, validated.manifest?.itemCount)
    }

    @Test
    fun extractAndValidateArchive_rejectsZipSlipEntries() {
        val cases = listOf("../escape.db", "/abs.db", "foo\\..\\..\\bar")
        cases.forEachIndexed { index, unsafeName ->
            val zipBytes = buildZip(unsafeName to validSqliteBytes)
            val stagingDir = tempFolder.newFolder("staging_slip_$index")
            val result = ZipInputStream(ByteArrayInputStream(zipBytes)).use { zipIn ->
                BackupArchiveValidator.extractAndValidateArchive(zipIn, stagingDir)
            }
            assertTrue("Expected error for $unsafeName", result is AppResult.Error)
            assertTrue(
                "Expected PathTraversalDetected for $unsafeName",
                (result as AppResult.Error).throwable is BackupError.PathTraversalDetected
            )
        }
    }

    @Test
    fun extractAndValidateArchive_rejectsMissingDatabase() {
        val manifest = BackupManifest(
            createdAt = 1_700_000_000_000L,
            itemCount = 0,
            dbSha256 = "abc",
            mediaFileCount = 0
        )
        val zipBytes = buildZip(
            BackupArchiveValidator.MANIFEST_FILE_NAME to
                BackupArchiveValidator.encodeManifest(manifest).toByteArray(Charsets.UTF_8)
        )
        val stagingDir = tempFolder.newFolder("staging_missing_db")
        val result = ZipInputStream(ByteArrayInputStream(zipBytes)).use { zipIn ->
            BackupArchiveValidator.extractAndValidateArchive(zipIn, stagingDir)
        }

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is BackupError.MissingDatabase)
    }

    @Test
    fun extractAndValidateArchive_rejectsCorruptedSqliteHeader() {
        val corruptDb = "corrupted bytes here 1234567890".toByteArray(Charsets.UTF_8)
        val zipBytes = buildZip(BackupArchiveValidator.DEFAULT_DB_FILE_NAME to corruptDb)
        val stagingDir = tempFolder.newFolder("staging_corrupt")
        val result = ZipInputStream(ByteArrayInputStream(zipBytes)).use { zipIn ->
            BackupArchiveValidator.extractAndValidateArchive(zipIn, stagingDir)
        }

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is BackupError.CorruptedDatabase)
    }

    @Test
    fun extractAndValidateArchive_rejectsChecksumMismatch() {
        val manifest = BackupManifest(
            createdAt = 1_700_000_000_000L,
            itemCount = 3,
            dbSha256 = "0".repeat(64),
            mediaFileCount = 0
        )
        val zipBytes = buildZip(
            BackupArchiveValidator.MANIFEST_FILE_NAME to
                BackupArchiveValidator.encodeManifest(manifest).toByteArray(Charsets.UTF_8),
            BackupArchiveValidator.DEFAULT_DB_FILE_NAME to validSqliteBytes
        )
        val stagingDir = tempFolder.newFolder("staging_checksum")
        val result = ZipInputStream(ByteArrayInputStream(zipBytes)).use { zipIn ->
            BackupArchiveValidator.extractAndValidateArchive(zipIn, stagingDir)
        }

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is BackupError.ChecksumMismatch)
    }

    @Test
    fun extractAndValidateArchive_rejectsMalformedManifestJson() {
        val zipBytes = buildZip(
            BackupArchiveValidator.MANIFEST_FILE_NAME to "{bad json".toByteArray(Charsets.UTF_8),
            BackupArchiveValidator.DEFAULT_DB_FILE_NAME to validSqliteBytes
        )
        val stagingDir = tempFolder.newFolder("staging_bad_manifest")
        val result = ZipInputStream(ByteArrayInputStream(zipBytes)).use { zipIn ->
            BackupArchiveValidator.extractAndValidateArchive(zipIn, stagingDir)
        }

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is BackupError.InvalidArchive)
    }

    @Test
    fun parseManifest_parsesValidJsonWithUnknownFieldsIgnored() {
        val json = """
            {
              "version": 1,
              "createdAt": 1700000000000,
              "dbFileName": "housave.db",
              "itemCount": 8,
              "dbSha256": "deadbeef",
              "mediaFileCount": 4,
              "futureField": "ignored"
            }
        """.trimIndent()
        val parsed = BackupArchiveValidator.parseManifest(json)
        assertNotNull(parsed)
        assertEquals(1, parsed?.version)
        assertEquals(8, parsed?.itemCount)
        assertEquals("deadbeef", parsed?.dbSha256)
        assertEquals(4, parsed?.mediaFileCount)
    }

    private fun buildZip(vararg entries: Pair<String, ByteArray>): ByteArray {
        return ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zip ->
                entries.forEach { (name, bytes) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
                zip.finish()
            }
            out.toByteArray()
        }
    }
}
