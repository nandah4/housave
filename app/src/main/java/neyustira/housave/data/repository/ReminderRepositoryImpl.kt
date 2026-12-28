package neyustira.housave.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.database.dao.ReminderDao
import neyustira.housave.data.mapper.toDomain
import neyustira.housave.data.mapper.toEntity
import neyustira.housave.domain.model.ItemReminder
import neyustira.housave.domain.repository.ReminderRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderRepositoryImpl @Inject constructor(
    private val reminderDao: ReminderDao,
    private val dispatchers: DispatcherProvider
) : ReminderRepository {

    override fun observeRemindersForItem(itemId: String): Flow<List<ItemReminder>> =
        reminderDao.observeByItemId(itemId)
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override suspend fun getRemindersForItem(itemId: String): List<ItemReminder> =
        withContext(dispatchers.io) {
            reminderDao.getByItemId(itemId).map { it.toDomain() }
        }

    override suspend fun getPendingReminders(): List<ItemReminder> =
        withContext(dispatchers.io) {
            reminderDao.getPendingReminders().map { it.toDomain() }
        }

    override suspend fun upsertReminders(reminders: List<ItemReminder>) {
        if (reminders.isEmpty()) return
        withContext(dispatchers.io) {
            reminderDao.upsertAll(reminders.map { it.toEntity() })
        }
    }

    override suspend fun markTriggered(id: String, updatedAt: Long) {
        withContext(dispatchers.io) {
            reminderDao.markTriggered(id, updatedAt)
        }
    }

    override suspend fun deleteRemindersForItem(itemId: String) {
        withContext(dispatchers.io) {
            reminderDao.deleteByItemId(itemId)
        }
    }
}
