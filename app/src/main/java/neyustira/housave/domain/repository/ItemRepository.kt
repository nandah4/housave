package neyustira.housave.domain.repository

import kotlinx.coroutines.flow.Flow
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemPhoto
import neyustira.housave.domain.model.ItemWithDetails

interface ItemRepository {
    fun observeAllItemsWithDetails(): Flow<List<ItemWithDetails>>
    fun observePinnedItems(): Flow<List<ItemWithDetails>>
    fun observeItemsByLocation(locationId: String): Flow<List<ItemWithDetails>>
    fun observeItemsByPathPrefix(pathPrefix: String): Flow<List<ItemWithDetails>>
    fun observeItemWithDetailsById(id: String): Flow<ItemWithDetails?>
    fun observePhotosForItem(itemId: String): Flow<List<ItemPhoto>>
    fun observeLowStockItems(): Flow<List<ItemWithDetails>>
    fun observeExpiringItems(untilEpochMs: Long): Flow<List<ItemWithDetails>>
    suspend fun getItemById(id: String): Item?
    suspend fun getActiveItemsWithExpiry(): List<Item>
    suspend fun getItemByQrCode(qrCode: String): Item?
    suspend fun getItemByExternalBarcode(barcode: String): Item?
    suspend fun getPhotosForItem(itemId: String): List<ItemPhoto>
    suspend fun getAllPhotoPathsForLocationTree(pathPrefix: String): List<String>
    suspend fun getCoverPhotoPathsForLocationTree(pathPrefix: String): List<String>
    suspend fun searchItems(query: String): List<ItemWithDetails>
    fun observeActiveItemCount(): Flow<Int>
    suspend fun countActiveItems(): Int
    suspend fun countItemsInLocationTree(pathPrefix: String): Int
    suspend fun upsertItem(item: Item)
    suspend fun replaceItemPhotos(itemId: String, photos: List<ItemPhoto>)
    suspend fun updateStock(itemId: String, quantity: Int, updatedAt: Long)
    suspend fun updatePinState(itemId: String, isPinned: Boolean, pinnedAt: Long?, updatedAt: Long)
    suspend fun softDeleteItem(id: String, deletedAt: Long)
    suspend fun hardDeleteItem(id: String)
    suspend fun rebuildFtsIndex()
    suspend fun syncFtsForItem(itemId: String)
}
