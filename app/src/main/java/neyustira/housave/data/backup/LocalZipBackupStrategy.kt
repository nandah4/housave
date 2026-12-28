package neyustira.housave.data.backup

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.database.AppDatabase
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.core.media.LocalFileManager
import neyustira.housave.domain.model.BackupActionType
import neyustira.housave.domain.model.BackupError
import neyustira.housave.domain.model.BackupLog
import neyustira.housave.domain.model.BackupProvider
import neyustira.housave.domain.model.BackupResult
import neyustira.housave.domain.model.BackupStatus
import neyustira.housave.domain.model.PendingRestoreHousekeeping
import neyustira.housave.domain.model.RestoreResult
import neyustira.housave.domain.repository.BackupLogRepository
import neyustira.housave.domain.repository.BackupStrategy
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.PreferencesRepository
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.FilterOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local-first ZIP backup and restore strategy backed by Android SAF URIs.
 * Export forces a SQLite WAL checkpoint before snapshotting the DB so recent
 * writes are included; restore validates in staging, keeps an emergency rollback
 * copy, and flags post-restore housekeeping for the fresh app restart.
 */
@Singleton
class LocalZipBackupStrategy @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val appDatabase: AppDatabase,
    private val localFileManager: LocalFileManager,
    private val backupLogRepository: BackupLogRepository,
    private val preferencesRepository: PreferencesRepository,
    private val itemRepository: ItemRepository,
    private val dispatchers: DispatcherProvider,
    private val logger: AppLogger
) : BackupStrategy {

    override val provider: BackupProvider = BackupProvider.LOCAL_ZIP

    override suspend fun exportBackup(
        targetUriString: String,
        suggestedFileName: String
    ): AppResult<BackupResult> = withContext(dispatchers.io) {
        val now = System.currentTimeMillis()
        val uri = Uri.parse(targetUriString)
        val resolvedName = resolveDisplayName(uri) ?: suggestedFileName
        val stagingDir = File(context.cacheDir, EXPORT_STAGING_DIR)
        val logId = UUID.randomUUID().toString()

        try {
            if (stagingDir.exists()) stagingDir.deleteRecursively()
            stagingDir.mkdirs()

            val itemCount = itemRepository.countActiveItems()
            // Flush WAL pages into the main database file before copying so the archive
            // contains every committed write without needing separate -wal/-shm files.
            appDatabase.openHelper.writableDatabase
                .query("PRAGMA wal_checkpoint(FULL)")
                .use { cursor -> cursor.moveToFirst() }

            val liveDbFile = context.getDatabasePath(AppDatabase.DATABASE_NAME)
            if (!liveDbFile.exists()) {
                return@withContext recordExportFailure(
                    logId = logId,
                    fileName = resolvedName,
                    error = BackupError.MissingDatabase("Active database file could not be found."),
                    timestamp = now
                )
            }

            val snapshotDbFile = File(stagingDir, BackupArchiveValidator.DEFAULT_DB_FILE_NAME)
            liveDbFile.copyTo(snapshotDbFile, overwrite = true)

            val rawOutput = context.contentResolver.openOutputStream(uri)
                ?: return@withContext recordExportFailure(
                    logId = logId,
                    fileName = resolvedName,
                    error = BackupError.IoFailure("Could not open destination file for writing."),
                    timestamp = now
                )

            val countingOutput = CountingOutputStream(BufferedOutputStream(rawOutput))
            countingOutput.use { output ->
                ZipOutputStream(output).use { zipOutput ->
                    BackupArchiveValidator.writeBackupArchive(
                        zipOutputStream = zipOutput,
                        dbFile = snapshotDbFile,
                        mediaDir = localFileManager.mediaRootDir(),
                        itemCount = itemCount,
                        createdAt = now
                    )
                }
            }

            val bytesWritten = countingOutput.bytesWritten
            backupLogRepository.insertLog(
                BackupLog(
                    id = logId,
                    provider = provider,
                    actionType = BackupActionType.BACKUP,
                    status = BackupStatus.SUCCESS,
                    fileName = resolvedName,
                    sizeBytes = bytesWritten,
                    itemCount = itemCount,
                    createdAt = now
                )
            )
            preferencesRepository.setLastBackupAt(now)
            logger.i(TAG, "Backup export succeeded bytes=$bytesWritten items=$itemCount")
            AppResult.Success(
                BackupResult(
                    fileName = resolvedName,
                    sizeBytes = bytesWritten,
                    itemCount = itemCount,
                    createdAt = now
                )
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            val error = if (throwable is BackupError) {
                throwable
            } else {
                BackupError.IoFailure(cause = throwable)
            }
            recordExportFailure(
                logId = logId,
                fileName = resolvedName,
                error = error,
                timestamp = now
            )
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    override suspend fun restoreBackup(
        sourceUriString: String,
        fileName: String
    ): AppResult<RestoreResult> = withContext(dispatchers.io) {
        val now = System.currentTimeMillis()
        val uri = Uri.parse(sourceUriString)
        val resolvedName = resolveDisplayName(uri) ?: fileName
        val stagingDir = File(context.cacheDir, RESTORE_STAGING_DIR)
        val emergencyDir = File(context.cacheDir, RESTORE_EMERGENCY_DIR)
        var emergencySnapshotReady = false

        try {
            val rawInput = context.contentResolver.openInputStream(uri)
                ?: return@withContext recordRestoreFailureBeforeClose(
                    fileName = resolvedName,
                    error = BackupError.IoFailure("Could not open selected backup file."),
                    timestamp = now
                )

            val reportedSize = resolveFileSize(uri)
            val countingInput = CountingInputStream(BufferedInputStream(rawInput))
            val validationResult = countingInput.use { input ->
                ZipInputStream(input).use { zipInput ->
                    BackupArchiveValidator.extractAndValidateArchive(zipInput, stagingDir)
                }
            }

            val validated = when (validationResult) {
                is AppResult.Success -> validationResult.data
                is AppResult.Error -> {
                    val error = validationResult.throwable as? BackupError
                        ?: BackupError.InvalidArchive(cause = validationResult.throwable)
                    return@withContext recordRestoreFailureBeforeClose(
                        fileName = resolvedName,
                        error = error,
                        timestamp = now
                    )
                }
            }

            val archiveSizeBytes = if (reportedSize > 0L) reportedSize else countingInput.bytesRead
            val liveDbFile = context.getDatabasePath(AppDatabase.DATABASE_NAME)
            val liveWalFile = File("${liveDbFile.path}-wal")
            val liveShmFile = File("${liveDbFile.path}-shm")
            val liveJournalFile = File("${liveDbFile.path}-journal")
            val liveMediaDir = localFileManager.mediaRootDir()

            // Snapshot the current database and media before closing Room so any
            // I/O failure during file replacement can roll back cleanly.
            createEmergencyBackup(
                emergencyDir = emergencyDir,
                liveDbFile = liveDbFile,
                liveWalFile = liveWalFile,
                liveShmFile = liveShmFile,
                liveMediaDir = liveMediaDir
            )
            emergencySnapshotReady = true

            // Force close the singleton before deleting WAL/SHM files or overwriting the DB.
            appDatabase.close()
            liveWalFile.delete()
            liveShmFile.delete()
            liveJournalFile.delete()

            liveDbFile.parentFile?.mkdirs()
            validated.databaseFile.copyTo(liveDbFile, overwrite = true)
            replaceMediaDirectory(
                stagedMediaDir = validated.mediaDir,
                liveMediaDir = liveMediaDir
            )

            val itemCount = validated.manifest?.itemCount ?: 0
            // Defer FTS rebuild, reminder rescheduling, backup log insertion, and widget refresh
            // to the fresh process startup after restart because AppDatabase is now closed.
            preferencesRepository.setPendingRestoreHousekeeping(
                PendingRestoreHousekeeping(
                    fileName = resolvedName,
                    sizeBytes = archiveSizeBytes,
                    itemCount = itemCount,
                    restoredAt = now
                )
            )
            logger.i(
                TAG,
                "Backup restore swapped files bytes=$archiveSizeBytes mediaFiles=${validated.mediaFileCount}"
            )
            AppResult.Success(
                RestoreResult(
                    fileName = resolvedName,
                    sizeBytes = archiveSizeBytes,
                    itemCount = itemCount
                )
            )
        } catch (cancellation: CancellationException) {
            if (emergencySnapshotReady) {
                rollbackFromEmergency(
                    emergencyDir = emergencyDir,
                    liveDbFile = context.getDatabasePath(AppDatabase.DATABASE_NAME),
                    liveMediaDir = localFileManager.mediaRootDir()
                )
            }
            throw cancellation
        } catch (throwable: Throwable) {
            val error = if (throwable is BackupError) {
                throwable
            } else {
                BackupError.IoFailure(cause = throwable)
            }
            logger.e(TAG, "Backup restore failed afterSwapAttempt=$emergencySnapshotReady", error)
            if (emergencySnapshotReady) {
                rollbackFromEmergency(
                    emergencyDir = emergencyDir,
                    liveDbFile = context.getDatabasePath(AppDatabase.DATABASE_NAME),
                    liveMediaDir = localFileManager.mediaRootDir()
                )
                AppResult.Error(error)
            } else {
                recordRestoreFailureBeforeClose(
                    fileName = resolvedName,
                    error = error,
                    timestamp = now
                )
            }
        } finally {
            stagingDir.deleteRecursively()
            emergencyDir.deleteRecursively()
        }
    }

    private suspend fun recordExportFailure(
        logId: String,
        fileName: String,
        error: BackupError,
        timestamp: Long
    ): AppResult.Error {
        logger.e(TAG, "Backup export failed reason=${error::class.simpleName}", error)
        runCatching {
            backupLogRepository.insertLog(
                BackupLog(
                    id = logId,
                    provider = provider,
                    actionType = BackupActionType.BACKUP,
                    status = BackupStatus.FAILED,
                    fileName = fileName,
                    errorMessage = error.message,
                    createdAt = timestamp
                )
            )
        }
        return AppResult.Error(error)
    }

    private suspend fun recordRestoreFailureBeforeClose(
        fileName: String,
        error: BackupError,
        timestamp: Long
    ): AppResult.Error {
        logger.w(TAG, "Backup restore rejected reason=${error::class.simpleName}")
        runCatching {
            backupLogRepository.insertLog(
                BackupLog(
                    id = UUID.randomUUID().toString(),
                    provider = provider,
                    actionType = BackupActionType.RESTORE,
                    status = BackupStatus.FAILED,
                    fileName = fileName,
                    errorMessage = error.message,
                    createdAt = timestamp
                )
            )
        }
        return AppResult.Error(error)
    }

    private fun createEmergencyBackup(
        emergencyDir: File,
        liveDbFile: File,
        liveWalFile: File,
        liveShmFile: File,
        liveMediaDir: File
    ) {
        if (emergencyDir.exists()) emergencyDir.deleteRecursively()
        emergencyDir.mkdirs()

        if (liveDbFile.exists()) {
            liveDbFile.copyTo(File(emergencyDir, AppDatabase.DATABASE_NAME), overwrite = true)
        }
        if (liveWalFile.exists()) {
            liveWalFile.copyTo(File(emergencyDir, "${AppDatabase.DATABASE_NAME}-wal"), overwrite = true)
        }
        if (liveShmFile.exists()) {
            liveShmFile.copyTo(File(emergencyDir, "${AppDatabase.DATABASE_NAME}-shm"), overwrite = true)
        }
        if (liveMediaDir.exists()) {
            val mediaBackupDir = File(emergencyDir, LocalFileManager.MEDIA_DIR_NAME)
            liveMediaDir.copyRecursively(mediaBackupDir, overwrite = true)
        }
    }

    private fun replaceMediaDirectory(
        stagedMediaDir: File?,
        liveMediaDir: File
    ) {
        if (liveMediaDir.exists()) {
            liveMediaDir.deleteRecursively()
        }
        if (stagedMediaDir != null && stagedMediaDir.exists()) {
            stagedMediaDir.copyRecursively(liveMediaDir, overwrite = true)
        } else {
            liveMediaDir.mkdirs()
        }
    }

    private fun rollbackFromEmergency(
        emergencyDir: File,
        liveDbFile: File,
        liveMediaDir: File
    ) {
        runCatching {
            val emergencyDb = File(emergencyDir, AppDatabase.DATABASE_NAME)
            val emergencyWal = File(emergencyDir, "${AppDatabase.DATABASE_NAME}-wal")
            val emergencyShm = File(emergencyDir, "${AppDatabase.DATABASE_NAME}-shm")
            val emergencyMedia = File(emergencyDir, LocalFileManager.MEDIA_DIR_NAME)

            val liveWalFile = File("${liveDbFile.path}-wal")
            val liveShmFile = File("${liveDbFile.path}-shm")
            liveWalFile.delete()
            liveShmFile.delete()

            if (emergencyDb.exists()) {
                emergencyDb.copyTo(liveDbFile, overwrite = true)
            }
            if (emergencyWal.exists()) {
                emergencyWal.copyTo(liveWalFile, overwrite = true)
            }
            if (emergencyShm.exists()) {
                emergencyShm.copyTo(liveShmFile, overwrite = true)
            }
            if (liveMediaDir.exists()) {
                liveMediaDir.deleteRecursively()
            }
            if (emergencyMedia.exists()) {
                emergencyMedia.copyRecursively(liveMediaDir, overwrite = true)
            } else {
                liveMediaDir.mkdirs()
            }
            logger.w(TAG, "Rolled back database and media from emergency backup")
        }.onFailure { rollbackError ->
            logger.e(TAG, "Emergency rollback encountered an error", rollbackError)
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun resolveFileSize(uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && cursor.moveToFirst()) cursor.getLong(index) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
    }

    private class CountingOutputStream(out: OutputStream) : FilterOutputStream(out) {
        var bytesWritten: Long = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            bytesWritten++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            bytesWritten += len
        }
    }

    private class CountingInputStream(input: InputStream) : FilterInputStream(input) {
        var bytesRead: Long = 0L
            private set

        override fun read(): Int {
            val result = super.read()
            if (result >= 0) bytesRead++
            return result
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val result = super.read(b, off, len)
            if (result > 0) bytesRead += result
            return result
        }
    }

    companion object {
        private const val EXPORT_STAGING_DIR = "backup_staging"
        private const val RESTORE_STAGING_DIR = "restore_staging"
        private const val RESTORE_EMERGENCY_DIR = "restore_emergency"
        private const val TAG = "[BackupEngine]"
    }
}
