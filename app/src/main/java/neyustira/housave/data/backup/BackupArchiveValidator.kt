package neyustira.housave.data.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import neyustira.housave.core.common.AppResult
import neyustira.housave.domain.model.BackupError
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupManifest(
    val version: Int = BackupArchiveValidator.MANIFEST_VERSION,
    val createdAt: Long,
    val dbFileName: String = BackupArchiveValidator.DEFAULT_DB_FILE_NAME,
    val itemCount: Int,
    val dbSha256: String,
    val mediaFileCount: Int
)

data class ValidatedBackup(
    val databaseFile: File,
    val mediaDir: File?,
    val manifest: BackupManifest?,
    val mediaFileCount: Int
)

/**
 * Pure JVM ZIP backup packager and security validator.
 * Separated from Android Context so archive safety checks (Zip Slip, zip bombs,
 * SQLite magic header, and SHA-256 verification) are thoroughly unit-testable.
 */
object BackupArchiveValidator {

    const val MANIFEST_FILE_NAME = "manifest.json"
    const val DEFAULT_DB_FILE_NAME = "housave.db"
    const val MEDIA_DIR_NAME = "media"
    const val MANIFEST_VERSION = 1

    const val MAX_ENTRY_BYTES = 100L * 1024L * 1024L // 100 MB per file
    const val MAX_TOTAL_BYTES = 500L * 1024L * 1024L // 500 MB uncompressed total
    const val MAX_ENTRY_COUNT = 10_000

    private const val BUFFER_SIZE = 8 * 1024
    private const val SQLITE_HEADER_LENGTH = 16
    private val SQLITE_MAGIC_BYTES: ByteArray =
        "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    private val WINDOWS_DRIVE_REGEX = Regex("^[A-Za-z]:.*")

    private val manifestJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Rejects empty paths, leading slashes, backslashes, Windows drive prefixes,
     * NUL bytes, and parent directory (`..`) segments to neutralize Zip Slip attacks.
     */
    fun isSafeZipEntryPath(entryName: String): Boolean {
        if (entryName.isBlank()) return false
        if (entryName.indexOf('\u0000') >= 0) return false
        if (entryName.startsWith("/") || entryName.startsWith("\\")) return false
        if (entryName.contains('\\')) return false
        if (WINDOWS_DRIVE_REGEX.matches(entryName)) return false

        val normalizedSegments = entryName.split('/').filter { it.isNotEmpty() }
        if (normalizedSegments.isEmpty()) return false
        if (normalizedSegments.any { it == ".." }) return false
        return true
    }

    fun isValidSqliteHeader(headerBytes: ByteArray): Boolean {
        if (headerBytes.size < SQLITE_HEADER_LENGTH) return false
        for (index in 0 until SQLITE_HEADER_LENGTH) {
            if (headerBytes[index] != SQLITE_MAGIC_BYTES[index]) return false
        }
        return true
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        FileInputStream(file).use { input ->
            var read = input.read(buffer)
            while (read >= 0) {
                if (read > 0) {
                    digest.update(buffer, 0, read)
                }
                read = input.read(buffer)
            }
        }
        return digest.digest().joinToString(separator = "") { byte ->
            "%02x".format(byte)
        }
    }

    fun encodeManifest(manifest: BackupManifest): String = manifestJson.encodeToString(manifest)

    fun parseManifest(jsonText: String): BackupManifest? {
        return try {
            manifestJson.decodeFromString<BackupManifest>(jsonText)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Writes `manifest.json`, the database snapshot, and all files under [mediaDir]
     * using portable relative paths (`media/items/...`, `media/locations/...`).
     */
    fun writeBackupArchive(
        zipOutputStream: ZipOutputStream,
        dbFile: File,
        mediaDir: File?,
        itemCount: Int,
        createdAt: Long
    ): BackupManifest {
        val dbSha256 = computeSha256(dbFile)
        val mediaFiles = collectMediaFiles(mediaDir)
        val manifest = BackupManifest(
            version = MANIFEST_VERSION,
            createdAt = createdAt,
            dbFileName = DEFAULT_DB_FILE_NAME,
            itemCount = itemCount,
            dbSha256 = dbSha256,
            mediaFileCount = mediaFiles.size
        )

        zipOutputStream.putNextEntry(ZipEntry(MANIFEST_FILE_NAME))
        zipOutputStream.write(encodeManifest(manifest).toByteArray(Charsets.UTF_8))
        zipOutputStream.closeEntry()

        zipOutputStream.putNextEntry(ZipEntry(DEFAULT_DB_FILE_NAME))
        copyFileToStream(dbFile, zipOutputStream)
        zipOutputStream.closeEntry()

        if (mediaDir != null && mediaFiles.isNotEmpty()) {
            mediaFiles.forEach { file ->
                val relativePath = file.relativeTo(mediaDir).invariantSeparatorsPath
                val entryName = "$MEDIA_DIR_NAME/$relativePath"
                if (isSafeZipEntryPath(entryName)) {
                    zipOutputStream.putNextEntry(ZipEntry(entryName))
                    copyFileToStream(file, zipOutputStream)
                    zipOutputStream.closeEntry()
                }
            }
        }

        zipOutputStream.finish()
        return manifest
    }

    /**
     * Extracts a ZIP archive into [stagingDir] while enforcing entry path safety,
     * decompression size limits, SQLite header integrity, and optional SHA-256 verification.
     */
    fun extractAndValidateArchive(
        zipInputStream: ZipInputStream,
        stagingDir: File
    ): AppResult<ValidatedBackup> {
        if (stagingDir.exists()) {
            stagingDir.deleteRecursively()
        }
        if (!stagingDir.mkdirs()) {
            return AppResult.Error(BackupError.IoFailure("Could not prepare staging directory."))
        }

        val stagingCanonicalPrefix = stagingDir.canonicalPath + File.separator
        val buffer = ByteArray(BUFFER_SIZE)
        var entryCount = 0
        var totalBytes = 0L
        var mediaFileCount = 0

        try {
            var entry = zipInputStream.nextEntry
            while (entry != null) {
                entryCount++
                if (entryCount > MAX_ENTRY_COUNT) {
                    return AppResult.Error(
                        BackupError.InvalidArchive("Backup archive contains too many entries.")
                    )
                }

                val entryName = entry.name
                if (!isSafeZipEntryPath(entryName)) {
                    return AppResult.Error(BackupError.PathTraversalDetected(entryName))
                }

                val targetFile = File(stagingDir, entryName)
                val targetCanonical = targetFile.canonicalPath
                // Second defense-in-depth canonical check after lexical segment validation.
                if (!targetCanonical.startsWith(stagingCanonicalPrefix)) {
                    return AppResult.Error(BackupError.PathTraversalDetected(entryName))
                }

                if (entry.isDirectory) {
                    targetFile.mkdirs()
                } else if (shouldExtractEntry(entryName)) {
                    targetFile.parentFile?.mkdirs()
                    var entryBytes = 0L
                    FileOutputStream(targetFile).use { output ->
                        var read = zipInputStream.read(buffer)
                        while (read >= 0) {
                            if (read > 0) {
                                entryBytes += read
                                totalBytes += read
                                if (entryBytes > MAX_ENTRY_BYTES || totalBytes > MAX_TOTAL_BYTES) {
                                    return AppResult.Error(
                                        BackupError.InvalidArchive("Backup archive exceeds safe size limits.")
                                    )
                                }
                                output.write(buffer, 0, read)
                            }
                            read = zipInputStream.read(buffer)
                        }
                    }
                    if (entryName.startsWith("$MEDIA_DIR_NAME/")) {
                        mediaFileCount++
                    }
                }

                zipInputStream.closeEntry()
                entry = zipInputStream.nextEntry
            }
        } catch (exception: ZipException) {
            return AppResult.Error(BackupError.InvalidArchive(cause = exception))
        } catch (exception: IOException) {
            return AppResult.Error(BackupError.IoFailure(cause = exception))
        }

        val manifestFile = File(stagingDir, MANIFEST_FILE_NAME)
        val manifest = if (manifestFile.exists()) {
            val parsed = parseManifest(manifestFile.readText(Charsets.UTF_8))
                ?: return AppResult.Error(
                    BackupError.InvalidArchive("Backup manifest is invalid or corrupted.")
                )
            if (!isSafeZipEntryPath(parsed.dbFileName) || parsed.dbFileName.contains('/')) {
                return AppResult.Error(BackupError.PathTraversalDetected(parsed.dbFileName))
            }
            parsed
        } else {
            null
        }

        val dbFileName = manifest?.dbFileName ?: DEFAULT_DB_FILE_NAME
        val dbFile = File(stagingDir, dbFileName)
        if (!dbFile.exists() || !dbFile.isFile) {
            return AppResult.Error(BackupError.MissingDatabase())
        }

        val header = ByteArray(SQLITE_HEADER_LENGTH)
        val headerRead = try {
            FileInputStream(dbFile).use { input -> input.read(header) }
        } catch (exception: IOException) {
            return AppResult.Error(BackupError.IoFailure(cause = exception))
        }
        if (headerRead < SQLITE_HEADER_LENGTH || !isValidSqliteHeader(header)) {
            return AppResult.Error(BackupError.CorruptedDatabase())
        }

        if (manifest != null && manifest.dbSha256.isNotBlank()) {
            val actualSha256 = computeSha256(dbFile)
            if (!actualSha256.equals(manifest.dbSha256.trim(), ignoreCase = true)) {
                return AppResult.Error(BackupError.ChecksumMismatch())
            }
        }

        val stagedMediaDir = File(stagingDir, MEDIA_DIR_NAME).takeIf { it.exists() && it.isDirectory }
        return AppResult.Success(
            ValidatedBackup(
                databaseFile = dbFile,
                mediaDir = stagedMediaDir,
                manifest = manifest,
                mediaFileCount = mediaFileCount
            )
        )
    }

    private fun shouldExtractEntry(entryName: String): Boolean {
        return entryName == MANIFEST_FILE_NAME ||
            entryName == DEFAULT_DB_FILE_NAME ||
            entryName.endsWith(".db") && !entryName.contains('/') ||
            entryName.startsWith("$MEDIA_DIR_NAME/")
    }

    private fun collectMediaFiles(mediaDir: File?): List<File> {
        if (mediaDir == null || !mediaDir.exists() || !mediaDir.isDirectory) return emptyList()
        return mediaDir.walkTopDown()
            .filter { it.isFile }
            .sortedBy { it.relativeTo(mediaDir).invariantSeparatorsPath }
            .toList()
    }

    private fun copyFileToStream(source: File, output: ZipOutputStream) {
        val buffer = ByteArray(BUFFER_SIZE)
        FileInputStream(source).use { input ->
            var read = input.read(buffer)
            while (read >= 0) {
                if (read > 0) {
                    output.write(buffer, 0, read)
                }
                read = input.read(buffer)
            }
        }
    }
}
