package neyustira.housave.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationError
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.repository.LocationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CreateLocationUseCaseTest {

    private val locationRepository: LocationRepository = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)

    @Test
    fun `rejects blank name without writing to repository`() = runTest {
        val useCase = CreateLocationUseCase(locationRepository, logger)

        val result = useCase(CreateLocationParams(name = "   "))

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is LocationError.BlankName)
        coVerify(exactly = 0) { locationRepository.upsertLocation(any()) }
    }

    @Test
    fun `creates nested location with computed path, depth, and QR code`() = runTest {
        val parent = Location(
            id = "parent-1",
            name = "Bedroom",
            locationType = LocationType.ROOM,
            depth = 0,
            pathIds = "/parent-1",
            fullPathName = "Bedroom",
            createdAt = 10L,
            updatedAt = 10L
        )
        coEvery { locationRepository.getLocationById("parent-1") } returns parent
        val savedSlot = slot<Location>()
        coEvery { locationRepository.upsertLocation(capture(savedSlot)) } returns Unit

        val useCase = CreateLocationUseCase(
            locationRepository = locationRepository,
            logger = logger,
            idGenerator = { "abcdef12-0000-4000-8000-000000000001" },
            clock = { 500L }
        )

        val result = useCase(
            CreateLocationParams(
                name = "  Top Drawer  ",
                parentId = "parent-1",
                locationType = LocationType.CONTAINER,
                iconName = "drawer",
                colorHex = "#4E342E"
            )
        )

        assertTrue(result is AppResult.Success)
        val created = savedSlot.captured
        assertEquals("parent-1", created.parentId)
        assertEquals("Top Drawer", created.name)
        assertEquals(1, created.depth)
        assertEquals("/parent-1/abcdef12-0000-4000-8000-000000000001", created.pathIds)
        assertEquals("Bedroom > Top Drawer", created.fullPathName)
        assertEquals("HS-LOC-ABCDEF12", created.qrCode)
        assertEquals(500L, created.createdAt)
        assertEquals(500L, created.updatedAt)
    }

    @Test
    fun `creates root location when parentId is null`() = runTest {
        val useCase = CreateLocationUseCase(
            locationRepository = locationRepository,
            logger = logger,
            idGenerator = { "11111111-2222-4333-8444-555555555555" },
            clock = { 200L }
        )
        val result = useCase(CreateLocationParams(name = "Garage", locationType = LocationType.ROOM))
        assertTrue(result is AppResult.Success)
        val loc = (result as AppResult.Success).data
        assertNull(loc.parentId)
        assertEquals(0, loc.depth)
        assertEquals("/11111111-2222-4333-8444-555555555555", loc.pathIds)
        assertEquals("Garage", loc.fullPathName)
    }

    @Test
    fun `returns ParentNotFound when parentId does not exist`() = runTest {
        coEvery { locationRepository.getLocationById("missing-parent") } returns null
        val useCase = CreateLocationUseCase(locationRepository, logger)

        val result = useCase(
            CreateLocationParams(name = "Top Drawer", parentId = "missing-parent")
        )

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is LocationError.ParentNotFound)
        coVerify(exactly = 0) { locationRepository.upsertLocation(any()) }
    }
}
