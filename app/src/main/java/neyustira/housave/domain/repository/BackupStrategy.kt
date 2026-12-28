package neyustira.housave.domain.repository

import neyustira.housave.core.common.AppResult
import neyustira.housave.domain.model.BackupProvider
import neyustira.housave.domain.model.BackupResult
import neyustira.housave.domain.model.RestoreResult

/**
 * Strategy contract for backup providers so v1.0 stays focused on local ZIP
 * archives while keeping room for future cloud providers (for example Google Drive).
 */
interface BackupStrategy {
    val provider: BackupProvider
    suspend fun exportBackup(
        targetUriString: String,
        suggestedFileName: String
    ): AppResult<BackupResult>

    suspend fun restoreBackup(
        sourceUriString: String,
        fileName: String
    ): AppResult<RestoreResult>
}
