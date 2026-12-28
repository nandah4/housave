package neyustira.housave.domain.usecase

import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.WidgetRefresher

/**
 * Toggles whether an item is pinned to Pinned Essentials on Home.
 * Pinning is intentionally uncapped in the data layer; the UI can guide users softly.
 */
class TogglePinItemUseCase(
    private val itemRepository: ItemRepository,
    private val logger: AppLogger,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val widgetRefresher: WidgetRefresher? = null
) {
    suspend operator fun invoke(itemId: String): AppResult<Item> {
        val result = runCatchingCancellable {
            val existing = itemRepository.getItemById(itemId) ?: throw ItemError.ItemNotFound
            val now = clock()
            val newPinned = !existing.isPinned
            val newPinnedAt = if (newPinned) now else null

            itemRepository.updatePinState(
                itemId = existing.id,
                isPinned = newPinned,
                pinnedAt = newPinnedAt,
                updatedAt = now
            )

            logger.i(TAG, "Updated pin state item=${existing.id} isPinned=$newPinned")
            widgetRefresher?.refreshAll()
            existing.copy(
                isPinned = newPinned,
                pinnedAt = newPinnedAt,
                updatedAt = now
            )
        }

        if (result is AppResult.Error) {
            logger.w(TAG, "Failed toggling pin state item=$itemId", result.throwable)
        }
        return result
    }

    private companion object {
        const val TAG = "[TogglePinItem]"
    }
}
