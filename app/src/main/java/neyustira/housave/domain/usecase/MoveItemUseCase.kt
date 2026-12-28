package neyustira.housave.domain.usecase

import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.model.LocationHistory
import neyustira.housave.domain.repository.HistoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.TransactionRunner
import neyustira.housave.domain.repository.WidgetRefresher
import java.util.UUID

data class MoveItemResult(
    val itemId: String,
    val historyId: String,
    val fromLocationId: String?,
    val fromLocationName: String,
    val toLocationId: String,
    val toLocationName: String,
    val previousLastMovedAt: Long?
)

/**
 * Atomically relocates an item to a new location, refreshes its FTS search document,
 * and appends a text snapshot to `item_location_histories` for the Last Seen timeline
 * and one-tap Undo.
 */
class MoveItemUseCase(
    private val itemRepository: ItemRepository,
    private val locationRepository: LocationRepository,
    private val historyRepository: HistoryRepository,
    private val transactionRunner: TransactionRunner,
    private val logger: AppLogger,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val widgetRefresher: WidgetRefresher? = null
) {
    suspend operator fun invoke(
        itemId: String,
        toLocationId: String,
        moveNote: String? = null
    ): AppResult<MoveItemResult> {
        val result = runCatchingCancellable {
            val moveResult = transactionRunner.runInTransaction {
                val item = itemRepository.getItemById(itemId) ?: throw ItemError.ItemNotFound
                val targetLocation = locationRepository.getLocationById(toLocationId)
                    ?: throw ItemError.LocationNotFound

                if (item.locationId == targetLocation.id) {
                    throw ItemError.SameLocation
                }

                val originLocation = locationRepository.getLocationById(item.locationId)
                val now = clock()
                val historyId = idGenerator()
                val updatedItem = item.copy(
                    locationId = targetLocation.id,
                    lastMovedAt = now,
                    updatedAt = now
                )

                // upsertItem updates the row in place and refreshes FTS inside ItemRepositoryImpl.
                itemRepository.upsertItem(updatedItem)
                historyRepository.insertHistory(
                    LocationHistory(
                        id = historyId,
                        itemId = item.id,
                        fromLocationId = item.locationId,
                        toLocationId = targetLocation.id,
                        fromLocationSnapshot = originLocation?.fullPathName,
                        toLocationSnapshot = targetLocation.fullPathName,
                        moveNote = moveNote?.trim()?.takeIf { it.isNotEmpty() },
                        movedAt = now
                    )
                )

                MoveItemResult(
                    itemId = item.id,
                    historyId = historyId,
                    fromLocationId = item.locationId,
                    fromLocationName = originLocation?.fullPathName.orEmpty(),
                    toLocationId = targetLocation.id,
                    toLocationName = targetLocation.fullPathName,
                    previousLastMovedAt = item.lastMovedAt
                )
            }

            logger.i(
                TAG,
                "Moved item=${moveResult.itemId} from=${moveResult.fromLocationId} " +
                    "to=${moveResult.toLocationId} history=${moveResult.historyId}"
            )
            widgetRefresher?.refreshAll()
            moveResult
        }

        if (result is AppResult.Error) {
            logger.w(TAG, "Failed moving item=$itemId to=$toLocationId", result.throwable)
        }
        return result
    }

    private companion object {
        const val TAG = "[MoveItem]"
    }
}
