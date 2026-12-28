package neyustira.housave.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import neyustira.housave.core.database.entity.ItemPhotoEntity

@Dao
interface ItemPhotoDao {

    @Query("SELECT * FROM item_photos WHERE item_id = :itemId ORDER BY is_primary DESC, created_at ASC")
    fun observeByItemId(itemId: String): Flow<List<ItemPhotoEntity>>

    @Query("SELECT * FROM item_photos WHERE item_id = :itemId ORDER BY is_primary DESC, created_at ASC")
    suspend fun getByItemId(itemId: String): List<ItemPhotoEntity>

    @Query(
        """
        SELECT p.file_path FROM item_photos p
        INNER JOIN items i ON p.item_id = i.id
        INNER JOIN locations l ON i.location_id = l.id
        WHERE l.path_ids = :pathPrefix OR l.path_ids LIKE :childPrefixPattern ESCAPE '\'
        """
    )
    suspend fun getPhotoPathsForLocationTree(
        pathPrefix: String,
        childPrefixPattern: String
    ): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(photos: List<ItemPhotoEntity>)

    @Query("DELETE FROM item_photos WHERE item_id = :itemId")
    suspend fun deleteByItemId(itemId: String)
}
