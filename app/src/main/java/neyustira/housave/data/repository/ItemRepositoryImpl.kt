package neyustira.housave.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.database.dao.ItemDao
import neyustira.housave.core.database.dao.ItemFtsDao
import neyustira.housave.core.database.dao.ItemPhotoDao
import neyustira.housave.core.database.dao.SqlLikeUtils
import neyustira.housave.data.mapper.toDomain
import neyustira.housave.data.mapper.toEntity
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemPhoto
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.repository.ItemRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ItemRepositoryImpl @Inject constructor(
    private val itemDao: ItemDao,
    private val itemPhotoDao: ItemPhotoDao,
    private val itemFtsDao: ItemFtsDao,
    private val ftsSyncHelper: ItemFtsSyncHelper,
    private val dispatchers: DispatcherProvider
) : ItemRepository {

    override fun observeAllItemsWithDetails(): Flow<List<ItemWithDetails>> =
        itemDao.observeAllWithDetails()
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observePinnedItems(): Flow<List<ItemWithDetails>> =
        itemDao.observePinned()
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeItemsByLocation(locationId: String): Flow<List<ItemWithDetails>> =
        itemDao.observeByLocation(locationId)
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeItemsByPathPrefix(pathPrefix: String): Flow<List<ItemWithDetails>> =
        itemDao.observeByPathPrefix(
            pathPrefix = pathPrefix,
            childPrefixPattern = SqlLikeUtils.childPathLikePattern(pathPrefix)
        )
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeItemWithDetailsById(id: String): Flow<ItemWithDetails?> =
        itemDao.observeWithDetailsById(id)
            .map { it?.toDomain() }
            .flowOn(dispatchers.io)

    override fun observePhotosForItem(itemId: String): Flow<List<ItemPhoto>> =
        itemPhotoDao.observeByItemId(itemId)
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeLowStockItems(): Flow<List<ItemWithDetails>> =
        itemDao.observeLowStock()
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeExpiringItems(untilEpochMs: Long): Flow<List<ItemWithDetails>> =
        itemDao.observeExpiring(untilEpochMs)
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override suspend fun getItemById(id: String): Item? = withContext(dispatchers.io) {
        itemDao.getById(id)?.toDomain()
    }

    override suspend fun getActiveItemsWithExpiry(): List<Item> = withContext(dispatchers.io) {
        itemDao.getActiveItemsWithExpiry().map { it.toDomain() }
    }

    override suspend fun getItemByQrCode(qrCode: String): Item? = withContext(dispatchers.io) {
        itemDao.getByQrCode(qrCode)?.toDomain()
    }

    override suspend fun getItemByExternalBarcode(barcode: String): Item? =
        withContext(dispatchers.io) {
            itemDao.getByExternalBarcode(barcode)?.toDomain()
        }

    override suspend fun getPhotosForItem(itemId: String): List<ItemPhoto> =
        withContext(dispatchers.io) {
            itemPhotoDao.getByItemId(itemId).map { it.toDomain() }
        }

    override suspend fun getAllPhotoPathsForLocationTree(pathPrefix: String): List<String> =
        withContext(dispatchers.io) {
            itemPhotoDao.getPhotoPathsForLocationTree(
                pathPrefix = pathPrefix,
                childPrefixPattern = SqlLikeUtils.childPathLikePattern(pathPrefix)
            )
        }

    override suspend fun getCoverPhotoPathsForLocationTree(pathPrefix: String): List<String> =
        withContext(dispatchers.io) {
            itemDao.getCoverPhotoPathsInLocationTree(
                pathPrefix = pathPrefix,
                childPrefixPattern = SqlLikeUtils.childPathLikePattern(pathPrefix)
            )
        }

    override suspend fun searchItems(query: String): List<ItemWithDetails> =
        withContext(dispatchers.io) {
            val matchQuery = ftsSyncHelper.buildPrefixMatchQuery(query)
            if (matchQuery.isBlank()) return@withContext emptyList()
            val matchedIds = itemFtsDao.searchItemIds(matchQuery).distinct()
            if (matchedIds.isEmpty()) return@withContext emptyList()
            matchedIds.chunked(SQL_BIND_CHUNK_SIZE)
                .flatMap { chunk -> itemDao.getWithDetailsByIds(chunk) }
                .sortedByDescending { it.item.updatedAt }
                .map { it.toDomain() }
        }

    override fun observeActiveItemCount(): Flow<Int> =
        itemDao.observeActiveItemCount().flowOn(dispatchers.io)

    override suspend fun countActiveItems(): Int = withContext(dispatchers.io) {
        itemDao.countActiveItems()
    }

    override suspend fun countItemsInLocationTree(pathPrefix: String): Int =
        withContext(dispatchers.io) {
            itemDao.countItemsInLocationTree(
                pathPrefix = pathPrefix,
                childPrefixPattern = SqlLikeUtils.childPathLikePattern(pathPrefix)
            )
        }

    override suspend fun upsertItem(item: Item) {
        withContext(dispatchers.io) {
            itemDao.upsert(item.toEntity())
            if (item.deletedAt != null) {
                ftsSyncHelper.removeItem(item.id)
            } else {
                ftsSyncHelper.syncItem(item.id)
            }
        }
    }

    override suspend fun replaceItemPhotos(itemId: String, photos: List<ItemPhoto>) {
        withContext(dispatchers.io) {
            itemPhotoDao.deleteByItemId(itemId)
            if (photos.isNotEmpty()) {
                itemPhotoDao.insertAll(photos.map { it.toEntity() })
            }
        }
    }

    override suspend fun updateStock(itemId: String, quantity: Int, updatedAt: Long) {
        withContext(dispatchers.io) {
            itemDao.updateStock(itemId, quantity.coerceAtLeast(0), updatedAt)
        }
    }

    override suspend fun updatePinState(
        itemId: String,
        isPinned: Boolean,
        pinnedAt: Long?,
        updatedAt: Long
    ) {
        withContext(dispatchers.io) {
            itemDao.updatePinState(itemId, isPinned, pinnedAt, updatedAt)
        }
    }

    override suspend fun softDeleteItem(id: String, deletedAt: Long) {
        withContext(dispatchers.io) {
            itemDao.softDelete(id, deletedAt)
            ftsSyncHelper.removeItem(id)
        }
    }

    override suspend fun hardDeleteItem(id: String) {
        withContext(dispatchers.io) {
            itemDao.hardDeleteById(id)
            ftsSyncHelper.removeItem(id)
        }
    }

    override suspend fun rebuildFtsIndex() {
        withContext(dispatchers.io) {
            ftsSyncHelper.rebuildAll()
        }
    }

    override suspend fun syncFtsForItem(itemId: String) {
        withContext(dispatchers.io) {
            ftsSyncHelper.syncItem(itemId)
        }
    }

    companion object {
        private const val SQL_BIND_CHUNK_SIZE = 500
    }
}
