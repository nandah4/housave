package neyustira.housave.domain.repository

import kotlinx.coroutines.flow.Flow
import neyustira.housave.domain.model.Category

interface CategoryRepository {
    fun observeAllCategories(): Flow<List<Category>>
    fun observeItemCountsByCategory(): Flow<Map<String, Int>>
    suspend fun getCategoryById(id: String): Category?
    suspend fun getCategoryByName(name: String): Category?
    suspend fun getCategoryByNameIncludingDeleted(name: String): Category?
    suspend fun upsertCategory(category: Category)
    suspend fun clearCategoryFromItems(categoryId: String, updatedAt: Long): Int
    suspend fun softDeleteCategory(id: String, deletedAt: Long)
}
