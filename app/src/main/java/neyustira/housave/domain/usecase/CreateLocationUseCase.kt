package neyustira.housave.domain.usecase

import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationError
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.repository.LocationRepository
import java.util.UUID

data class CreateLocationParams(
    val name: String,
    val parentId: String? = null,
    val locationType: LocationType = LocationType.SPOT,
    val iconName: String? = null,
    val colorHex: String? = null,
    val photoPath: String? = null,
    val notes: String? = null
)

/**
 * Validates and creates a new node anywhere in the N-level location tree with
 * deterministic UUID v4 identity, materialized path, and a unique HS-LOC-* QR code.
 */
class CreateLocationUseCase(
    private val locationRepository: LocationRepository,
    private val logger: AppLogger,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    suspend operator fun invoke(params: CreateLocationParams): AppResult<Location> {
        val cleanName = params.name.trim()
        if (cleanName.isBlank()) {
            return AppResult.Error(LocationError.BlankName)
        }

        return runCatchingCancellable {
            val parent = params.parentId?.let { parentId ->
                locationRepository.getLocationById(parentId)
                    ?: throw LocationError.ParentNotFound
            }

            val id = idGenerator()
            val now = clock()
            val location = Location(
                id = id,
                parentId = parent?.id,
                name = cleanName,
                locationType = params.locationType,
                depth = LocationTreeHelper.computeDepth(parent),
                pathIds = LocationTreeHelper.buildPathIds(parent, id),
                fullPathName = LocationTreeHelper.buildFullPathName(parent, cleanName),
                iconName = params.iconName,
                colorHex = params.colorHex,
                photoPath = params.photoPath,
                qrCode = LocationTreeHelper.generateQrCode(id),
                notes = params.notes?.trim()?.takeIf { it.isNotEmpty() },
                createdAt = now,
                updatedAt = now
            )

            locationRepository.upsertLocation(location)
            logger.i(
                TAG,
                "Created location=$id parent=${parent?.id ?: "root"} type=${location.locationType} depth=${location.depth}"
            )
            location
        }.also { result ->
            if (result is AppResult.Error) {
                logger.w(TAG, "Failed to create location", result.throwable)
            }
        }
    }

    private companion object {
        const val TAG = "[CreateLocation]"
    }
}
