package neyustira.housave.data.repository

import neyustira.housave.core.database.dao.ItemDao
import neyustira.housave.core.database.dao.ItemFtsDao
import neyustira.housave.core.database.entity.ItemFtsEntity
import neyustira.housave.core.database.model.ItemWithDetailsTuple
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the standalone `items_fts` virtual table aligned with joined item,
 * location, and category text so instant search stays accurate across renames.
 */
@Singleton
class ItemFtsSyncHelper @Inject constructor(
    private val itemDao: ItemDao,
    private val itemFtsDao: ItemFtsDao
) {
    suspend fun syncItem(itemId: String) {
        itemFtsDao.deleteByItemId(itemId)
        val details = itemDao.getWithDetailsById(itemId) ?: return
        itemFtsDao.insert(details.toFtsEntity())
    }

    suspend fun syncItems(itemIds: List<String>) {
        if (itemIds.isEmpty()) return
        val distinctIds = itemIds.distinct()
        // Chunk bound lists to stay well under SQLite's 999 host-parameter limit on large subtrees.
        distinctIds.chunked(SQL_BIND_CHUNK_SIZE).forEach { chunk ->
            itemFtsDao.deleteByItemIds(chunk)
            val rows = itemDao.getWithDetailsByIds(chunk).map { it.toFtsEntity() }
            if (rows.isNotEmpty()) {
                itemFtsDao.insertAll(rows)
            }
        }
    }

    suspend fun removeItem(itemId: String) {
        itemFtsDao.deleteByItemId(itemId)
    }

    suspend fun removeItems(itemIds: List<String>) {
        if (itemIds.isEmpty()) return
        itemIds.distinct().chunked(SQL_BIND_CHUNK_SIZE).forEach { chunk ->
            itemFtsDao.deleteByItemIds(chunk)
        }
    }

    suspend fun rebuildAll() {
        itemFtsDao.clearAll()
        val rows = itemDao.getAllWithDetailsOnce().map { it.toFtsEntity() }
        if (rows.isNotEmpty()) {
            itemFtsDao.insertAll(rows)
        }
    }

    /**
     * Converts raw user text into a safe FTS4 prefix query so punctuation
     * (quotes, hyphens, asterisks) never throws a SQLite syntax exception.
     */
    fun buildPrefixMatchQuery(rawQuery: String): String {
        val tokens = rawQuery
            .trim()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotBlank() }
        return tokens.joinToString(separator = " ") { "$it*" }
    }

    private fun ItemWithDetailsTuple.toFtsEntity(): ItemFtsEntity = ItemFtsEntity(
        itemId = item.id,
        name = item.name,
        description = item.description.orEmpty(),
        locationPath = locationFullPath,
        categoryName = categoryName.orEmpty()
    )

    companion object {
        private const val SQL_BIND_CHUNK_SIZE = 500
    }
}
