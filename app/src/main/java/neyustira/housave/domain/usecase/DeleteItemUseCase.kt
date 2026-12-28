package neyustira.housave.domain.usecase

import kotlinx.coroutines.CancellationException
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.repository.ExpiryReminderScheduler
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.MediaStorage
import neyustira.housave.domain.repository.TransactionRunner
import neyustira.housave.domain.repository.WidgetRefresher

/**
 * Permanently deletes an item and cascades its photos, histories, reminders, and FTS entry.
 * Reminders and WebP files are cleaned up strictly after the DB transaction commits so a
 * rolled-back delete never destroys media or drops alerts for a surviving record.
 */
class DeleteItemUseCase(
    private val itemRepository: ItemRepository,
    private val mediaStorage: MediaStorage,
    private val expiryReminderScheduler: ExpiryReminderScheduler,
    private val transactionRunner: TransactionRunner,
    private val logger: AppLogger,
    private val widgetRefresher: WidgetRefresher? = null
) {
    suspend operator fun invoke(itemId: String): AppResult<Unit> {
        var photoPathsToDelete: List<String> = emptyList()

        val result = runCatchingCancellable {
            transactionRunner.runInTransaction {
                val existing = itemRepository.getItemById(itemId) ?: throw ItemError.ItemNotFound
                val itemPhotos = itemRepository.getPhotosForItem(itemId)
                photoPathsToDelete = buildSet {
                    existing.coverPhotoPath?.takeIf { it.isNotBlank() }?.let { add(it) }
                    itemPhotos.forEach { photo ->
                        if (photo.filePath.isNotBlank()) add(photo.filePath)
                    }
                }.toList()

                itemRepository.hardDeleteItem(itemId)
            }

            try {
                expiryReminderScheduler.cancelForItem(itemId)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                logger.w(TAG, "Failed cancelling reminder for deleted item=$itemId", throwable)
            }

            if (photoPathsToDelete.isNotEmpty()) {
                try {
                    mediaStorage.deleteFiles(photoPathsToDelete)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (throwable: Throwable) {
                    logger.w(
                        TAG,
                        "Failed deleting ${photoPathsToDelete.size} media files for item=$itemId",
                        throwable
                    )
                }
            }

            logger.i(TAG, "Deleted item=$itemId mediaFiles=${photoPathsToDelete.size}")
            widgetRefresher?.refreshAll()
            Unit
        }

        if (result is AppResult.Error) {
            logger.w(TAG, "Failed deleting item=$itemId", result.throwable)
        }
        return result
    }

    private companion object {
        const val TAG = "[DeleteItem]"
    }
}
