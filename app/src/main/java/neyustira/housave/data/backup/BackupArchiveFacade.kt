package neyustira.housave.data.backup

import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.BackupError
import neyustira.housave.domain.model.BackupProvider
import neyustira.housave.domain.model.BackupResult
import neyustira.housave.domain.model.RestoreResult
import neyustira.housave.domain.repository.BackupStrategy
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Facade coordinating backup strategies so ViewModels never depend on archive
 * compression, SAF stream handling, or provider selection directly.
 */
@Singleton
class BackupArchiveFacade @Inject constructor(
    private val localZipBackupStrategy: LocalZipBackupStrategy,
    private val logger: AppLogger
) {
    private val strategies: Map<BackupProvider, BackupStrategy> = mapOf(
        BackupProvider.LOCAL_ZIP to localZipBackupStrategy
    )

    fun suggestBackupFileName(
        timestampMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val stamp = FILE_NAME_FORMATTER.format(Instant.ofEpochMilli(timestampMs).atZone(zoneId))
        return "housave-backup-$stamp.zip"
    }

    suspend fun exportBackup(
        targetUriString: String,
        suggestedFileName: String = suggestBackupFileName(),
        provider: BackupProvider = BackupProvider.LOCAL_ZIP
    ): AppResult<BackupResult> {
        val strategy = strategies[provider]
            ?: return AppResult.Error(BackupError.IoFailure("Backup provider is not available."))
        logger.i(TAG, "Starting backup export provider=$provider")
        return strategy.exportBackup(targetUriString, suggestedFileName)
    }

    suspend fun restoreBackup(
        sourceUriString: String,
        fileName: String = DEFAULT_RESTORE_FILE_NAME,
        provider: BackupProvider = BackupProvider.LOCAL_ZIP
    ): AppResult<RestoreResult> {
        val strategy = strategies[provider]
            ?: return AppResult.Error(BackupError.IoFailure("Backup provider is not available."))
        logger.i(TAG, "Starting backup restore provider=$provider")
        return strategy.restoreBackup(sourceUriString, fileName)
    }

    companion object {
        private const val DEFAULT_RESTORE_FILE_NAME = "housave-backup.zip"
        private const val TAG = "[BackupEngine]"
        private val FILE_NAME_FORMATTER = DateTimeFormatter.ofPattern(
            "yyyyMMdd-HHmm",
            Locale.ENGLISH
        )
    }
}
