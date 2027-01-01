package neyustira.housave.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import neyustira.housave.core.database.entity.ItemEntity
import neyustira.housave.core.database.model.ItemWithDetailsTuple

data class CategoryItemCount(
    @ColumnInfo(name = "category_id")
    val categoryId: String,
    @ColumnInfo(name = "item_count")
    val itemCount: Int
)

private const val ITEM_WITH_DETAILS_SELECT = """
    SELECT
        i.*,
        l.name AS location_name,
        l.full_path_name AS location_full_path,
        l.path_ids AS location_path_ids,
        l.color_hex AS location_color_hex,
        l.icon_name AS location_icon_name,
        c.name AS category_name,
        c.icon_name AS category_icon_name,
        c.color_hex AS category_color_hex
    FROM items i
    INNER JOIN locations l ON i.location_id = l.id
    LEFT JOIN categories c ON i.category_id = c.id AND c.deleted_at IS NULL
"""

@Dao
interface ItemDao {

    @Query(
        """
        $ITEM_WITH_DETAILS_SELECT
        WHERE i.deleted_at IS NULL AND l.deleted_at IS NULL
        ORDER BY i.updated_at DESC
        """
    )
    fun observeAllWithDetails(): Flow<List<ItemWithDetailsTuple>>

    @Query(
        """
        $ITEM_WITH_DETAILS_SELECT
        WHERE i.deleted_at IS NULL AND l.deleted_at IS NULL AND i.is_pinned = 1
        ORDER BY i.pinned_at DESC, i.updated_at DESC
        """
    )
    fun observePinned(): Flow<List<ItemWithDetailsTuple>>

    @Query(
        """
        $ITEM_WITH_DETAILS_SELECT
        WHERE i.deleted_at IS NULL AND l.deleted_at IS NULL AND i.location_id = :locationId
        ORDER BY i.name ASC
        """
    )
    fun observeByLocation(locationId: String): Flow<List<ItemWithDetailsTuple>>

    @Query(
        """
        $ITEM_WITH_DETAILS_SELECT
        WHERE i.deleted_at IS NULL AND l.deleted_at IS NULL
          AND (l.path_ids = :pathPrefix OR l.path_ids LIKE :childPrefixPattern ESCAPE '\')
        ORDER BY i.name ASC
        """
    )
    fun observeByPathPrefix(
        pathPrefix: String,
        childPrefixPattern: String
    ): Flow<List<ItemWithDetailsTuple>>

    @Query(
        """
        $ITEM_WITH_DETAILS_SELECT
        WHERE i.id = :id AND i.deleted_at IS NULL AND l.deleted_at IS NULL
        LIMIT 1
        """
    )
    fun observeWithDetailsById(id: String): Flow<ItemWithDetailsTuple?>

    @Query(
        """
        $ITEM_WITH_DETAILS_SELECT
        WHERE i.id = :id AND i.deleted_at IS NULL AND l.deleted_at IS NULL
        LIMIT 1
        """
    )
    suspend fun getWithDetailsById(id: String): ItemWithDetailsTuple?

    @Query(
        """
        $ITEM_WITH_DETAILS_SELECT
        WHERE i.id IN (:ids) AND i.deleted_at IS NULL AND l.deleted_at IS NULL
        ORDER BY i.updated_at DESC
        """
    )
    suspend fun getWithDetailsByIds(ids: List<String>): List<ItemWithDetailsTuple>

    @Query(
        """
        $ITEM_WITH_DETAILS_SELECT
        WHERE i.deleted_at IS NULL AND l.deleted_at IS NULL
        """
    )
    suspend fun getAllWithDetailsOnce(): List<ItemWithDetailsTuple>

    @Query(
        """
        $ITEM_WITH_DETAILS_SELECT
        WHERE i.deleted_at IS NULL AND l.deleted_at IS NULL
          AND i.is_consumable = 1
          AND (i.quantity <= 0 OR (i.min_quantity IS NOT NULL AND i.quantity <= i.min_quantity))
        ORDER BY i.quantity ASC, i.name ASC
        """
    )
    fun observeLowStock(): Flow<List<ItemWithDetailsTuple>>

    @Query(
        """
        $ITEM_WITH_DETAILS_SELECT
        WHERE i.deleted_at IS NULL AND l.deleted_at IS NULL
          AND i.expiry_date IS NOT NULL
          AND i.expiry_date <= :untilEpochMs
        ORDER BY i.expiry_date ASC
        """
    )
    fun observeExpiring(untilEpochMs: Long): Flow<List<ItemWithDetailsTuple>>

    @Query("SELECT * FROM items WHERE id = :id AND deleted_at IS NULL LIMIT 1")
    suspend fun getById(id: String): ItemEntity?

    @Query(
        """
        SELECT i.* FROM items i
        INNER JOIN locations l ON i.location_id = l.id
        WHERE i.deleted_at IS NULL AND l.deleted_at IS NULL AND i.expiry_date IS NOT NULL
        """
    )
    suspend fun getActiveItemsWithExpiry(): List<ItemEntity>

    @Query("SELECT * FROM items WHERE qr_code = :qrCode AND deleted_at IS NULL LIMIT 1")
    suspend fun getByQrCode(qrCode: String): ItemEntity?

    @Query("SELECT * FROM items WHERE external_barcode = :barcode AND deleted_at IS NULL LIMIT 1")
    suspend fun getByExternalBarcode(barcode: String): ItemEntity?

    @Query("SELECT COUNT(*) FROM items WHERE deleted_at IS NULL")
    suspend fun countActiveItems(): Int

    @Query(
        """
        SELECT COUNT(*) FROM items i
        INNER JOIN locations l ON i.location_id = l.id
        WHERE i.deleted_at IS NULL AND l.deleted_at IS NULL
        """
    )
    fun observeActiveItemCount(): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM items i
        INNER JOIN locations l ON i.location_id = l.id
        WHERE i.deleted_at IS NULL AND l.deleted_at IS NULL
          AND (l.path_ids = :pathPrefix OR l.path_ids LIKE :childPrefixPattern ESCAPE '\')
        """
    )
    suspend fun countItemsInLocationTree(
        pathPrefix: String,
        childPrefixPattern: String
    ): Int

    @Query(
        """
        SELECT i.id FROM items i
        INNER JOIN locations l ON i.location_id = l.id
        WHERE i.deleted_at IS NULL
          AND (l.path_ids = :pathPrefix OR l.path_ids LIKE :childPrefixPattern ESCAPE '\')
        """
    )
    suspend fun getItemIdsInLocationTree(
        pathPrefix: String,
        childPrefixPattern: String
    ): List<String>

    @Query(
        """
        SELECT i.cover_photo_path FROM items i
        INNER JOIN locations l ON i.location_id = l.id
        WHERE i.cover_photo_path IS NOT NULL
          AND i.cover_photo_path != ''
          AND (l.path_ids = :pathPrefix OR l.path_ids LIKE :childPrefixPattern ESCAPE '\')
        """
    )
    suspend fun getCoverPhotoPathsInLocationTree(
        pathPrefix: String,
        childPrefixPattern: String
    ): List<String>

    @Query("SELECT id FROM items WHERE category_id = :categoryId AND deleted_at IS NULL")
    suspend fun getItemIdsByCategory(categoryId: String): List<String>

    @Query(
        """
        SELECT i.category_id AS category_id, COUNT(*) AS item_count
        FROM items i
        INNER JOIN locations l ON i.location_id = l.id
        WHERE i.deleted_at IS NULL AND l.deleted_at IS NULL AND i.category_id IS NOT NULL
        GROUP BY i.category_id
        """
    )
    fun observeItemCountsByCategory(): Flow<List<CategoryItemCount>>

    @Query(
        """
        UPDATE items
        SET category_id = NULL, updated_at = :updatedAt
        WHERE category_id = :categoryId AND deleted_at IS NULL
        """
    )
    suspend fun clearCategoryFromItems(categoryId: String, updatedAt: Long): Int

    // Use @Upsert instead of REPLACE so SQLite updates in place without cascading
    // deletes onto item_photos, item_location_histories, and item_reminders.
    @Upsert
    suspend fun upsert(item: ItemEntity)

    @Query("UPDATE items SET quantity = :quantity, updated_at = :updatedAt WHERE id = :itemId")
    suspend fun updateStock(itemId: String, quantity: Int, updatedAt: Long)

    @Query(
        """
        UPDATE items
        SET is_pinned = :isPinned, pinned_at = :pinnedAt, updated_at = :updatedAt
        WHERE id = :itemId
        """
    )
    suspend fun updatePinState(itemId: String, isPinned: Boolean, pinnedAt: Long?, updatedAt: Long)

    @Query("UPDATE items SET deleted_at = :deletedAt, updated_at = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long)

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun hardDeleteById(id: String)
}
