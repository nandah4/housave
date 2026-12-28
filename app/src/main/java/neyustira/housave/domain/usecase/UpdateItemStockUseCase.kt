package neyustira.housave.domain.usecase

import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.repository.ItemRepository

/**
 * Updates an item's quantity in place, clamping negative values to zero so
 * rapid stepper taps never push household stock counts below zero.
 */
class UpdateItemStockUseCase(
    private val itemRepository: ItemRepository,
    private val logger: AppLogger,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    suspend operator fun invoke(itemId: String, newQuantity: Int): AppResult<Item> {
        val result = runCatchingCancellable {
            val existing = itemRepository.getItemById(itemId) ?: throw ItemError.ItemNotFound
            val clampedQty = newQuantity.coerceAtLeast(0)
            val now = clock()

            itemRepository.updateStock(
                itemId = existing.id,
                quantity = clampedQty,
                updatedAt = now
            )

            logger.i(TAG, "Updated stock item=${existing.id} qty=$clampedQty")
            existing.copy(
                quantity = clampedQty,
                updatedAt = now
            )
        }

        if (result is AppResult.Error) {
            logger.w(TAG, "Failed updating stock item=$itemId", result.throwable)
        }
        return result
    }

    private companion object {
        const val TAG = "[UpdateItemStock]"
    }
}
