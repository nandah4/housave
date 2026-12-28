package neyustira.housave.domain.repository

import kotlinx.coroutines.flow.Flow
import neyustira.housave.domain.model.ItemReminder

interface ReminderRepository {
    fun observeRemindersForItem(itemId: String): Flow<List<ItemReminder>>
    suspend fun getRemindersForItem(itemId: String): List<ItemReminder>
    suspend fun getPendingReminders(): List<ItemReminder>
    suspend fun upsertReminders(reminders: List<ItemReminder>)
    suspend fun markTriggered(id: String, updatedAt: Long)
    suspend fun deleteRemindersForItem(itemId: String)
}
