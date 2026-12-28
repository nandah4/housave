package neyustira.housave.domain.repository

import kotlinx.coroutines.flow.Flow
import neyustira.housave.domain.model.BackupLog

interface BackupLogRepository {
    fun observeBackupLogs(): Flow<List<BackupLog>>
    suspend fun insertLog(log: BackupLog)
    suspend fun updateLog(log: BackupLog)
}
