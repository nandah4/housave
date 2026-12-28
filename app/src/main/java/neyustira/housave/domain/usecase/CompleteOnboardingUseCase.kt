package neyustira.housave.domain.usecase

import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.model.RoomPreset
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.PreferencesRepository
import neyustira.housave.domain.repository.TransactionRunner
import java.util.Locale
import java.util.UUID

/**
 * Persists selected onboarding room presets with valid root materialized paths
 * and flips the onboarding completion flag so the next launch goes straight to Home.
 */
class CompleteOnboardingUseCase(
    private val locationRepository: LocationRepository,
    private val preferencesRepository: PreferencesRepository,
    private val transactionRunner: TransactionRunner,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    suspend operator fun invoke(selectedPresets: List<RoomPreset>): AppResult<Int> {
        return runCatchingCancellable {
            val now = clock()
            val uniquePresets = selectedPresets.distinctBy { it.name.trim().lowercase(Locale.ROOT) }

            val createdCount = transactionRunner.runInTransaction {
                // Skip preset creation if rooms already exist so retrying onboarding
                // after a partial failure never creates duplicate root rooms.
                if (uniquePresets.isEmpty() || locationRepository.countActiveLocations() > 0) {
                    return@runInTransaction 0
                }

                val rooms = uniquePresets.map { preset ->
                    val id = idGenerator()
                    val cleanName = preset.name.trim()
                    Location(
                        id = id,
                        parentId = null,
                        name = cleanName,
                        locationType = LocationType.ROOM,
                        depth = 0,
                        pathIds = "/$id",
                        fullPathName = cleanName,
                        iconName = preset.iconName,
                        colorHex = preset.colorHex,
                        qrCode = formatLocationQrCode(id),
                        createdAt = now,
                        updatedAt = now
                    )
                }

                locationRepository.upsertLocations(rooms)
                rooms.size
            }

            // Flip DataStore only after the Room transaction commits so a failed
            // DB write never strands a new user on an empty Home screen.
            preferencesRepository.setOnboardingCompleted(true)
            createdCount
        }
    }

    private fun formatLocationQrCode(locationId: String): String {
        return "HS-LOC-${locationId.replace("-", "").take(8).uppercase(Locale.ROOT)}"
    }
}
