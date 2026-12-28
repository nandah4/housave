package neyustira.housave.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import neyustira.housave.core.database.entity.ItemFtsEntity

@Dao
interface ItemFtsDao {

    @Insert
    suspend fun insert(entry: ItemFtsEntity)

    @Insert
    suspend fun insertAll(entries: List<ItemFtsEntity>)

    @Query("DELETE FROM items_fts WHERE item_id = :itemId")
    suspend fun deleteByItemId(itemId: String)

    @Query("DELETE FROM items_fts WHERE item_id IN (:itemIds)")
    suspend fun deleteByItemIds(itemIds: List<String>)

    @Query("DELETE FROM items_fts")
    suspend fun clearAll()

    @Query("SELECT item_id FROM items_fts WHERE items_fts MATCH :matchQuery")
    suspend fun searchItemIds(matchQuery: String): List<String>
}
