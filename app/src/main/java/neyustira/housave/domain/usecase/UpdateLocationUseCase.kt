package neyustira.housave.domain.usecase

import kotlinx.coroutines.CancellationException
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationError
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.MediaStorage
import neyustira.housave.domain.repository.TransactionRunner
import neyustira.housave.domain.repository.WidgetRefresher

data class UpdateLocationParams(
    val locationId: String,
    val name: String,
    val newParentId: String?,
    val locationType: LocationType,
    val iconName: String? = null,
    val colorHex: String? = null,
    val photoPath: String? = null,
    val notes: String? = null
)

/**
 * Updates a location's metadata, name, or parent while keeping every descendant's
 * materialized path, depth, and FTS search text atomically synchronized.
 */
class UpdateLocationUseCase(
    private val locationRepository: LocationRepository,
    private val mediaStorage: MediaStorage,
    private val transactionRunner: TransactionRunner,
    private val logger: AppLogger,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val widgetRefresher: WidgetRefresher? = null
) {
    suspend operator fun invoke(params: UpdateLocationParams): AppResult<Location> {
        val cleanName = params.name.trim()
        if (cleanName.isBlank()) {
            return AppResult.Error(LocationError.BlankName)
        }

        var replacedPhotoPath: String? = null
        var updatedCount = 0

        val result = runCatchingCancellable {
            val updatedSource = transactionRunner.runInTransaction {
                val source = locationRepository.getLocationById(params.locationId)
                    ?: throw LocationError.LocationNotFound

                val newParent = params.newParentId?.let { parentId ->
                    locationRepository.getLocationById(parentId)
                        ?: throw LocationError.ParentNotFound
                }

                if (LocationTreeHelper.isCircularMove(source, newParent)) {
                    throw LocationError.CircularMove
                }

                val subtreeNodes = locationRepository.getDescendantsByPathPrefix(source.pathIds)
                val descendants = subtreeNodes.filter { it.id != source.id }
                val updatedNodes = LocationTreeHelper.computeSubtreeUpdates(
                    source = source,
                    updatedName = cleanName,
                    newParent = newParent,
                    descendants = descendants,
                    nowEpochMs = clock(),
                    updatedType = params.locationType,
                    updatedIconName = params.iconName,
                    updatedColorHex = params.colorHex,
                    updatedPhotoPath = params.photoPath,
                    updatedNotes = params.notes
                )

                locationRepository.upsertLocations(updatedNodes)
                updatedCount = updatedNodes.size

                if (!source.photoPath.isNullOrBlank() && source.photoPath != params.photoPath) {
                    replacedPhotoPath = source.photoPath
                }

                updatedNodes.first()
            }

            // Clean up the replaced cover photo only after the transaction commits
            // so a failed update never leaves the old record pointing at a missing file.
            replacedPhotoPath?.let { oldPath ->
                try {
                    mediaStorage.deleteFile(oldPath)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (throwable: Throwable) {
                    logger.w(TAG, "Failed to remove replaced location photo=$oldPath", throwable)
                }
            }

            logger.i(
                TAG,
                "Updated location=${updatedSource.id} parent=${updatedSource.parentId ?: "root"} subtreeCount=$updatedCount"
            )
            widgetRefresher?.refreshAll()
            updatedSource
        }

        if (result is AppResult.Error) {
            logger.w(TAG, "Failed to update location=${params.locationId}", result.throwable)
        }
        return result
    }

    private companion object {
        const val TAG = "[UpdateLocation]"
    }
}
