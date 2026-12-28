package neyustira.housave.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.database.dao.HistoryDao
import neyustira.housave.data.mapper.toDomain
import neyustira.housave.data.mapper.toEntity
import neyustira.housave.domain.model.LocationHistory
import neyustira.housave.domain.repository.HistoryRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HistoryRepositoryImpl @Inject constructor(
    private val historyDao: HistoryDao,
    private val dispatchers: DispatcherProvider
) : HistoryRepository {

    override fun observeHistoryForItem(itemId: String, limit: Int): Flow<List<LocationHistory>> =
        historyDao.observeByItemId(itemId, limit)
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override suspend fun insertHistory(entry: LocationHistory) {
        withContext(dispatchers.io) {
            historyDao.insert(entry.toEntity())
        }
    }

    override suspend fun deleteHistoryEntry(id: String) {
        withContext(dispatchers.io) {
            historyDao.deleteById(id)
        }
    }
}
