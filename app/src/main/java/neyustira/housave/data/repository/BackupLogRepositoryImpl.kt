package neyustira.housave.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.database.dao.BackupLogDao
import neyustira.housave.data.mapper.toDomain
import neyustira.housave.data.mapper.toEntity
import neyustira.housave.domain.model.BackupLog
import neyustira.housave.domain.repository.BackupLogRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupLogRepositoryImpl @Inject constructor(
    private val backupLogDao: BackupLogDao,
    private val dispatchers: DispatcherProvider
) : BackupLogRepository {

    override fun observeBackupLogs(): Flow<List<BackupLog>> =
        backupLogDao.observeAll()
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override suspend fun insertLog(log: BackupLog) {
        withContext(dispatchers.io) {
            backupLogDao.insert(log.toEntity())
        }
    }

    override suspend fun updateLog(log: BackupLog) {
        withContext(dispatchers.io) {
            backupLogDao.update(log.toEntity())
        }
    }
}
