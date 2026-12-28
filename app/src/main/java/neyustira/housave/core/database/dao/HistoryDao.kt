package neyustira.housave.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import neyustira.housave.core.database.entity.ItemLocationHistoryEntity

@Dao
interface HistoryDao {

    @Query(
        """
        SELECT * FROM item_location_histories
        WHERE item_id = :itemId
        ORDER BY moved_at DESC
        LIMIT :limit
        """
    )
    fun observeByItemId(itemId: String, limit: Int): Flow<List<ItemLocationHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ItemLocationHistoryEntity)

    @Query("DELETE FROM item_location_histories WHERE id = :id")
    suspend fun deleteById(id: String)
}
