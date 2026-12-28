package neyustira.housave.domain.usecase

import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.domain.model.LocationDeleteSummary
import neyustira.housave.domain.model.LocationError
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository

/**
 * Computes the exact number of sub-locations and items that will be permanently
 * removed when deleting a location, backing the confirmation dialog copy.
 */
class GetLocationDeleteSummaryUseCase(
    private val locationRepository: LocationRepository,
    private val itemRepository: ItemRepository
) {
    suspend operator fun invoke(locationId: String): AppResult<LocationDeleteSummary> {
        return runCatchingCancellable {
            val location = locationRepository.getLocationById(locationId)
                ?: throw LocationError.LocationNotFound

            val descendantCount = locationRepository.countDescendantsByPathPrefix(location.pathIds)
            val itemCount = itemRepository.countItemsInLocationTree(location.pathIds)

            LocationDeleteSummary(
                locationId = location.id,
                locationName = location.name,
                descendantCount = descendantCount,
                itemCount = itemCount
            )
        }
    }
}
