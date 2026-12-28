package neyustira.housave.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.database.dao.CategoryDao
import neyustira.housave.core.database.dao.ItemDao
import neyustira.housave.data.mapper.toDomain
import neyustira.housave.data.mapper.toEntity
import neyustira.housave.domain.model.Category
import neyustira.housave.domain.repository.CategoryRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val categoryDao: CategoryDao,
    private val itemDao: ItemDao,
    private val ftsSyncHelper: ItemFtsSyncHelper,
    private val dispatchers: DispatcherProvider
) : CategoryRepository {

    override fun observeAllCategories(): Flow<List<Category>> =
        categoryDao.observeAll()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeItemCountsByCategory(): Flow<Map<String, Int>> =
        itemDao.observeItemCountsByCategory()
            .map { rows -> rows.associate { it.categoryId to it.itemCount } }
            .flowOn(dispatchers.io)

    override suspend fun getCategoryById(id: String): Category? = withContext(dispatchers.io) {
        categoryDao.getById(id)?.toDomain()
    }

    override suspend fun getCategoryByName(name: String): Category? = withContext(dispatchers.io) {
        categoryDao.getByName(name.trim())?.toDomain()
    }

    override suspend fun getCategoryByNameIncludingDeleted(name: String): Category? =
        withContext(dispatchers.io) {
            categoryDao.getByNameIncludingDeleted(name.trim())?.toDomain()
        }

    override suspend fun upsertCategory(category: Category) {
        withContext(dispatchers.io) {
            categoryDao.upsert(category.toEntity())
            val affectedItemIds = itemDao.getItemIdsByCategory(category.id)
            ftsSyncHelper.syncItems(affectedItemIds)
        }
    }

    override suspend fun clearCategoryFromItems(categoryId: String, updatedAt: Long): Int =
        withContext(dispatchers.io) {
            val affectedItemIds = itemDao.getItemIdsByCategory(categoryId)
            val cleared = itemDao.clearCategoryFromItems(categoryId, updatedAt)
            if (affectedItemIds.isNotEmpty()) {
                ftsSyncHelper.syncItems(affectedItemIds)
            }
            cleared
        }

    override suspend fun softDeleteCategory(id: String, deletedAt: Long) {
        withContext(dispatchers.io) {
            val affectedItemIds = itemDao.getItemIdsByCategory(id)
            categoryDao.softDelete(id, deletedAt)
            ftsSyncHelper.syncItems(affectedItemIds)
        }
    }
}
