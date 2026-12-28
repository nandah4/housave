package neyustira.housave.domain.usecase

import kotlinx.coroutines.CancellationException
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Category
import neyustira.housave.domain.model.CategoryError
import neyustira.housave.domain.repository.CategoryRepository
import neyustira.housave.domain.repository.TransactionRunner
import java.util.UUID

data class SaveCategoryRequest(
    val editingCategoryId: String? = null,
    val name: String,
    val iconName: String,
    val colorHex: String
)

/**
 * Creates or updates a category while enforcing case-insensitive uniqueness and
 * safely restoring soft-deleted rows so Room's UNIQUE index on `name` never crashes.
 */
class SaveCategoryUseCase(
    private val categoryRepository: CategoryRepository,
    private val logger: AppLogger,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    suspend operator fun invoke(request: SaveCategoryRequest): AppResult<Category> {
        val trimmedName = request.name.trim()
        if (trimmedName.isEmpty()) {
            return AppResult.Error(CategoryError.BlankName)
        }

        val now = clock()
        return try {
            val editingId = request.editingCategoryId
            val matchingByName = categoryRepository.getCategoryByNameIncludingDeleted(trimmedName)

            val saved = if (editingId != null) {
                val existing = categoryRepository.getCategoryById(editingId)
                    ?: return AppResult.Error(CategoryError.CategoryNotFound)
                if (matchingByName != null && matchingByName.id != existing.id) {
                    return AppResult.Error(CategoryError.DuplicateName)
                }
                existing.copy(
                    name = trimmedName,
                    iconName = request.iconName,
                    colorHex = request.colorHex,
                    updatedAt = now
                )
            } else if (matchingByName != null) {
                if (matchingByName.deletedAt == null) {
                    return AppResult.Error(CategoryError.DuplicateName)
                }
                // Restore the previously soft-deleted row in place to satisfy the UNIQUE name index.
                matchingByName.copy(
                    name = trimmedName,
                    iconName = request.iconName,
                    colorHex = request.colorHex,
                    updatedAt = now,
                    deletedAt = null
                )
            } else {
                Category(
                    id = idGenerator(),
                    name = trimmedName,
                    iconName = request.iconName,
                    colorHex = request.colorHex,
                    isDefault = false,
                    sortOrder = CUSTOM_SORT_ORDER,
                    createdAt = now,
                    updatedAt = now,
                    deletedAt = null
                )
            }

            categoryRepository.upsertCategory(saved)
            val action = when {
                editingId != null -> "updated"
                matchingByName != null -> "restored"
                else -> "created"
            }
            logger.i(TAG, "Category $action id=${saved.id} isDefault=${saved.isDefault}")
            AppResult.Success(saved)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            logger.e(TAG, "Failed saving category editingId=${request.editingCategoryId}", throwable)
            AppResult.Error(throwable)
        }
    }

    private companion object {
        const val CUSTOM_SORT_ORDER = 100
        const val TAG = "[CategoryManager]"
    }
}

/**
 * Soft-deletes a custom category while clearing its reference on active items
 * inside one transaction so items keep their records and FTS stays synchronized.
 */
class DeleteCategoryUseCase(
    private val categoryRepository: CategoryRepository,
    private val transactionRunner: TransactionRunner,
    private val logger: AppLogger,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    suspend operator fun invoke(categoryId: String): AppResult<Int> {
        val category = categoryRepository.getCategoryById(categoryId)
            ?: return AppResult.Error(CategoryError.CategoryNotFound)
        if (category.isDefault) {
            return AppResult.Error(CategoryError.DefaultCategoryProtected)
        }

        val now = clock()
        return try {
            val clearedItemCount = transactionRunner.runInTransaction {
                val affected = categoryRepository.clearCategoryFromItems(categoryId, now)
                categoryRepository.softDeleteCategory(categoryId, now)
                affected
            }
            logger.i(TAG, "Deleted custom category id=$categoryId clearedItems=$clearedItemCount")
            AppResult.Success(clearedItemCount)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            logger.e(TAG, "Failed deleting category id=$categoryId", throwable)
            AppResult.Error(throwable)
        }
    }

    private companion object {
        const val TAG = "[CategoryManager]"
    }
}
