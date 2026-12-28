package neyustira.housave.domain.usecase

import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.repository.HistoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.TransactionRunner
import neyustira.housave.domain.repository.WidgetRefresher

/**
 * Reverts a recent [MoveItemUseCase] execution inside one transaction by restoring the
 * previous location and timestamp, removing the synthetic history entry, and refreshing FTS.
 */
class UndoMoveItemUseCase(
    private val itemRepository: ItemRepository,
    private val locationRepository: LocationRepository,
    private val historyRepository: HistoryRepository,
    private val transactionRunner: TransactionRunner,
    private val logger: AppLogger,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val widgetRefresher: WidgetRefresher? = null
) {
    suspend operator fun invoke(moveResult: MoveItemResult): AppResult<Unit> {
        val result = runCatchingCancellable {
            transactionRunner.runInTransaction {
                val item = itemRepository.getItemById(moveResult.itemId)
                    ?: throw ItemError.ItemNotFound
                // Do not clobber a newer relocation if the item moved again before Undo was tapped.
                if (item.locationId != moveResult.toLocationId) {
                    throw ItemError.UndoUnavailable
                }
                val originId = moveResult.fromLocationId
                    ?: throw ItemError.UndoUnavailable

                // Reject undo if the origin location was deleted while the Snackbar was visible.
                locationRepository.getLocationById(originId)
                    ?: throw ItemError.UndoUnavailable

                val restoredItem = item.copy(
                    locationId = originId,
                    lastMovedAt = moveResult.previousLastMovedAt,
                    updatedAt = clock()
                )

                itemRepository.upsertItem(restoredItem)
                historyRepository.deleteHistoryEntry(moveResult.historyId)
            }

            logger.i(
                TAG,
                "Undid move item=${moveResult.itemId} history=${moveResult.historyId} " +
                    "restoredLocation=${moveResult.fromLocationId}"
            )
            widgetRefresher?.refreshAll()
            Unit
        }

        if (result is AppResult.Error) {
            logger.w(TAG, "Failed undoing move item=${moveResult.itemId}", result.throwable)
        }
        return result
    }

    private companion object {
        const val TAG = "[UndoMoveItem]"
    }
}
