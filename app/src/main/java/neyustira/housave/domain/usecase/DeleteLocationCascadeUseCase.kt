package neyustira.housave.domain.usecase

import kotlinx.coroutines.CancellationException
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.DeleteLocationResult
import neyustira.housave.domain.model.LocationError
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.MediaStorage
import neyustira.housave.domain.repository.TransactionRunner
import neyustira.housave.domain.repository.WidgetRefresher

/**
 * Permanently removes a location subtree, all nested items (cascading photos,
 * history, and reminders via foreign keys), FTS entries, and associated WebP files.
 */
class DeleteLocationCascadeUseCase(
    private val locationRepository: LocationRepository,
    private val itemRepository: ItemRepository,
    private val mediaStorage: MediaStorage,
    private val transactionRunner: TransactionRunner,
    private val logger: AppLogger,
    private val widgetRefresher: WidgetRefresher? = null
) {
    suspend operator fun invoke(locationId: String): AppResult<DeleteLocationResult> {
        return runCatchingCancellable {
            var collectedPhotoPaths: List<String> = emptyList()
            var deletedLocationCount = 0
            var deletedItemCount = 0

            transactionRunner.runInTransaction {
                val source = locationRepository.getLocationById(locationId)
                    ?: throw LocationError.LocationNotFound

                val subtreeLocations = locationRepository.getDescendantsByPathPrefix(source.pathIds)
                deletedLocationCount = subtreeLocations.size
                deletedItemCount = itemRepository.countItemsInLocationTree(source.pathIds)

                // Collect every relative photo path before deleting rows because foreign-key
                // cascades wipe item_photos and locations in the same transaction. Query
                // locations without a deleted_at filter so soft-deleted child covers are cleaned too.
                val locationPhotos = locationRepository.getLocationPhotoPathsInTree(source.pathIds)
                val itemPhotos = itemRepository.getAllPhotoPathsForLocationTree(source.pathIds)
                val itemCoverPhotos = itemRepository.getCoverPhotoPathsForLocationTree(source.pathIds)
                collectedPhotoPaths = (locationPhotos + itemPhotos + itemCoverPhotos)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()

                locationRepository.hardDeleteByPathPrefix(source.pathIds)
            }

            // Delete WebP files strictly after DB commit so a rolled-back transaction
            // never destroys photos that live records still reference. Missing files
            // log a warning rather than failing an already committed delete.
            if (collectedPhotoPaths.isNotEmpty()) {
                try {
                    mediaStorage.deleteFiles(collectedPhotoPaths)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (throwable: Throwable) {
                    logger.w(
                        TAG,
                        "Some media files could not be removed after deleting location=$locationId count=${collectedPhotoPaths.size}",
                        throwable
                    )
                }
            }

            logger.i(
                TAG,
                "Cascade deleted location=$locationId locations=$deletedLocationCount items=$deletedItemCount photos=${collectedPhotoPaths.size}"
            )
            widgetRefresher?.refreshAll()

            DeleteLocationResult(
                deletedLocationCount = deletedLocationCount,
                deletedItemCount = deletedItemCount,
                cleanedPhotoCount = collectedPhotoPaths.size
            )
        }.also { result ->
            if (result is AppResult.Error) {
                logger.e(TAG, "Failed cascade delete for location=$locationId", result.throwable)
            }
        }
    }

    private companion object {
        const val TAG = "[DeleteLocationCascade]"
    }
}
