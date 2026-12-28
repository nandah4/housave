package neyustira.housave.domain.repository

import kotlinx.coroutines.flow.Flow
import neyustira.housave.domain.model.LocationHistory

interface HistoryRepository {
    fun observeHistoryForItem(itemId: String, limit: Int = 5): Flow<List<LocationHistory>>
    suspend fun insertHistory(entry: LocationHistory)
    suspend fun deleteHistoryEntry(id: String)
}
