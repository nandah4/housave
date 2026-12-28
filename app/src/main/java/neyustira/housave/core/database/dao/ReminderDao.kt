package neyustira.housave.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import neyustira.housave.core.database.entity.ItemReminderEntity

@Dao
interface ReminderDao {

    @Query("SELECT * FROM item_reminders WHERE item_id = :itemId ORDER BY trigger_at ASC")
    fun observeByItemId(itemId: String): Flow<List<ItemReminderEntity>>

    @Query("SELECT * FROM item_reminders WHERE item_id = :itemId ORDER BY trigger_at ASC")
    suspend fun getByItemId(itemId: String): List<ItemReminderEntity>

    @Query("SELECT * FROM item_reminders WHERE is_enabled = 1 AND is_triggered = 0 ORDER BY trigger_at ASC")
    suspend fun getPendingReminders(): List<ItemReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(reminders: List<ItemReminderEntity>)

    @Query("UPDATE item_reminders SET is_triggered = 1, updated_at = :updatedAt WHERE id = :id")
    suspend fun markTriggered(id: String, updatedAt: Long)

    @Query("DELETE FROM item_reminders WHERE item_id = :itemId")
    suspend fun deleteByItemId(itemId: String)
}
