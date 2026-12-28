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
import neyustira.housave.domain.repository.MediaStorage
import neyustira.housave.domain.repository.TransactionRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLocationUseCaseTest {

    private val locationRepository: LocationRepository = mockk(relaxed = true)
    private val mediaStorage: MediaStorage = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)
    private var transactionCallCount = 0
    private val transactionRunner = object : TransactionRunner {
        override suspend fun <T> runInTransaction(block: suspend () -> T): T {
            transactionCallCount++
            return block()
        }
    }

    private fun loc(
        id: String,
        name: String,
        parentId: String? = null,
        depth: Int = 0,
        pathIds: String = "/$id",
        fullPathName: String = name,
        photoPath: String? = null
    ) = Location(
        id = id,
        parentId = parentId,
        name = name,
        locationType = LocationType.ROOM,
        depth = depth,
        pathIds = pathIds,
        fullPathName = fullPathName,
        photoPath = photoPath,
        createdAt = 10L,
        updatedAt = 10L
    )

    @Test
    fun `rejects circular move into descendant without updating repository`() = runTest {
        val bedroom = loc("loc_1", "Bedroom", pathIds = "/loc_1")
        val drawer = loc(
            id = "loc_2",
            name = "Drawer",
            parentId = "loc_1",
            depth = 1,
            pathIds = "/loc_1/loc_2",
            fullPathName = "Bedroom > Drawer"
        )
        coEvery { locationRepository.getLocationById("loc_1") } returns bedroom
        coEvery { locationRepository.getLocationById("loc_2") } returns drawer

        val useCase = UpdateLocationUseCase(locationRepository, mediaStorage, transactionRunner, logger)
        val result = useCase(
            UpdateLocationParams(
                locationId = "loc_1",
                name = "Bedroom",
                newParentId = "loc_2",
                locationType = LocationType.ROOM
            )
        )

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is LocationError.CircularMove)
        coVerify(exactly = 0) { locationRepository.upsertLocations(any()) }
    }

    @Test
    fun `rename updates source and all descendants inside a transaction`() = runTest {
        val bedroom = loc("loc_1", "Bedroom", pathIds = "/loc_1", photoPath = "media/locations/old.webp")
        val desk = loc(
            id = "loc_2",
            name = "Desk",
            parentId = "loc_1",
            depth = 1,
            pathIds = "/loc_1/loc_2",
            fullPathName = "Bedroom > Desk"
        )
        val drawer = loc(
            id = "loc_3",
            name = "Top Drawer",
            parentId = "loc_2",
            depth = 2,
            pathIds = "/loc_1/loc_2/loc_3",
            fullPathName = "Bedroom > Desk > Top Drawer"
        )

        coEvery { locationRepository.getLocationById("loc_1") } returns bedroom
        coEvery { locationRepository.getDescendantsByPathPrefix("/loc_1") } returns listOf(bedroom, desk, drawer)
        val batchSlot = slot<List<Location>>()
        coEvery { locationRepository.upsertLocations(capture(batchSlot)) } returns Unit

        val useCase = UpdateLocationUseCase(
            locationRepository = locationRepository,
            mediaStorage = mediaStorage,
            transactionRunner = transactionRunner,
            logger = logger,
            clock = { 777L }
        )

        val result = useCase(
            UpdateLocationParams(
                locationId = "loc_1",
                name = "Master Bedroom",
                newParentId = null,
                locationType = LocationType.ROOM,
                photoPath = "media/locations/new.webp"
            )
        )

        assertTrue(result is AppResult.Success)
        assertEquals(1, transactionCallCount)
        assertEquals(3, batchSlot.captured.size)
        val updatedById = batchSlot.captured.associateBy { it.id }
        assertEquals("Master Bedroom", updatedById.getValue("loc_1").fullPathName)
        assertEquals("Master Bedroom > Desk", updatedById.getValue("loc_2").fullPathName)
        assertEquals("Master Bedroom > Desk > Top Drawer", updatedById.getValue("loc_3").fullPathName)
        coVerify(exactly = 1) { mediaStorage.deleteFile("media/locations/old.webp") }
    }

    @Test
    fun `does not delete replaced photo when transaction fails`() = runTest {
        val bedroom = loc("loc_1", "Bedroom", pathIds = "/loc_1", photoPath = "media/locations/old.webp")
        coEvery { locationRepository.getLocationById("loc_1") } returns bedroom
        coEvery { locationRepository.getDescendantsByPathPrefix("/loc_1") } returns listOf(bedroom)
        coEvery { locationRepository.upsertLocations(any()) } throws IllegalStateException("db error")

        val useCase = UpdateLocationUseCase(locationRepository, mediaStorage, transactionRunner, logger)
        val result = useCase(
            UpdateLocationParams(
                locationId = "loc_1",
                name = "Master Bedroom",
                newParentId = null,
                locationType = LocationType.ROOM,
                photoPath = "media/locations/new.webp"
            )
        )

        assertTrue(result is AppResult.Error)
        coVerify(exactly = 0) { mediaStorage.deleteFile(any()) }
    }

    @Test
    fun `rejects blank name without opening transaction`() = runTest {
        val useCase = UpdateLocationUseCase(locationRepository, mediaStorage, transactionRunner, logger)
        val result = useCase(
            UpdateLocationParams(
                locationId = "loc_1",
                name = "   ",
                newParentId = null,
                locationType = LocationType.ROOM
            )
        )

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is LocationError.BlankName)
        assertEquals(0, transactionCallCount)
    }

    @Test
    fun `returns LocationNotFound when source location is missing`() = runTest {
        coEvery { locationRepository.getLocationById("missing") } returns null
        val useCase = UpdateLocationUseCase(locationRepository, mediaStorage, transactionRunner, logger)

        val result = useCase(
            UpdateLocationParams(
                locationId = "missing",
                name = "Renamed",
                newParentId = null,
                locationType = LocationType.ROOM
            )
        )

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is LocationError.LocationNotFound)
    }

    @Test
    fun `returns ParentNotFound when newParentId is missing`() = runTest {
        val bedroom = loc("loc_1", "Bedroom", pathIds = "/loc_1")
        coEvery { locationRepository.getLocationById("loc_1") } returns bedroom
        coEvery { locationRepository.getLocationById("missing-parent") } returns null
        val useCase = UpdateLocationUseCase(locationRepository, mediaStorage, transactionRunner, logger)

        val result = useCase(
            UpdateLocationParams(
                locationId = "loc_1",
                name = "Bedroom",
                newParentId = "missing-parent",
                locationType = LocationType.ROOM
            )
        )

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is LocationError.ParentNotFound)
    }

    @Test
    fun `allows moving into sibling with overlapping prefix and cleans cleared cover photo`() = runTest {
        val room1 = loc("loc_1", "Room One", pathIds = "/loc_1", photoPath = "media/locations/old.webp")
        val room10 = loc("loc_10", "Room Ten", pathIds = "/loc_10")
        coEvery { locationRepository.getLocationById("loc_1") } returns room1
        coEvery { locationRepository.getLocationById("loc_10") } returns room10
        coEvery { locationRepository.getDescendantsByPathPrefix("/loc_1") } returns listOf(room1)
        val batchSlot = slot<List<Location>>()
        coEvery { locationRepository.upsertLocations(capture(batchSlot)) } returns Unit

        val useCase = UpdateLocationUseCase(
            locationRepository = locationRepository,
            mediaStorage = mediaStorage,
            transactionRunner = transactionRunner,
            logger = logger,
            clock = { 900L }
        )

        val result = useCase(
            UpdateLocationParams(
                locationId = "loc_1",
                name = "Annex",
                newParentId = "loc_10",
                locationType = LocationType.SPOT,
                photoPath = null
            )
        )

        assertTrue(result is AppResult.Success)
        val updated = batchSlot.captured.single()
        assertEquals("loc_10", updated.parentId)
        assertEquals(1, updated.depth)
        assertEquals("/loc_10/loc_1", updated.pathIds)
        assertEquals("Room Ten > Annex", updated.fullPathName)
        coVerify(exactly = 1) { mediaStorage.deleteFile("media/locations/old.webp") }
    }
}
