package neyustira.housave.domain.usecase

import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import neyustira.housave.core.common.AppResult
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationError
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GetLocationDeleteSummaryUseCaseTest {

    private val locationRepository: LocationRepository = mockk()
    private val itemRepository: ItemRepository = mockk()

    @Test
    fun `returns exact descendant and item counts`() = runTest {
        val room = Location(
            id = "loc_1",
            name = "Bedroom",
            locationType = LocationType.ROOM,
            depth = 0,
            pathIds = "/loc_1",
            fullPathName = "Bedroom",
            createdAt = 1L,
            updatedAt = 1L
        )
        coEvery { locationRepository.getLocationById("loc_1") } returns room
        coEvery { locationRepository.countDescendantsByPathPrefix("/loc_1") } returns 4
        coEvery { itemRepository.countItemsInLocationTree("/loc_1") } returns 11

        val useCase = GetLocationDeleteSummaryUseCase(locationRepository, itemRepository)
        val result = useCase("loc_1")

        assertTrue(result is AppResult.Success)
        val summary = (result as AppResult.Success).data
        assertEquals("loc_1", summary.locationId)
        assertEquals("Bedroom", summary.locationName)
        assertEquals(4, summary.descendantCount)
        assertEquals(11, summary.itemCount)
    }

    @Test
    fun `returns LocationNotFound when location does not exist`() = runTest {
        coEvery { locationRepository.getLocationById("missing") } returns null

        val useCase = GetLocationDeleteSummaryUseCase(locationRepository, itemRepository)
        val result = useCase("missing")

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is LocationError.LocationNotFound)
    }
}
