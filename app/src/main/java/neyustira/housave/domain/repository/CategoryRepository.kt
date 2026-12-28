package neyustira.housave.domain.repository

import kotlinx.coroutines.flow.Flow
import neyustira.housave.domain.model.Category

interface CategoryRepository {
    fun observeAllCategories(): Flow<List<Category>>
    suspend fun getCategoryById(id: String): Category?
    suspend fun getCategoryByName(name: String): Category?
    suspend fun upsertCategory(category: Category)
    suspend fun softDeleteCategory(id: String, deletedAt: Long)
}
