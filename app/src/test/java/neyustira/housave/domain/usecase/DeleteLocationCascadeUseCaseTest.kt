package neyustira.housave.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationError
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.MediaStorage
import neyustira.housave.domain.repository.TransactionRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeleteLocationCascadeUseCaseTest {

    private val locationRepository: LocationRepository = mockk(relaxed = true)
    private val itemRepository: ItemRepository = mockk(relaxed = true)
    private val mediaStorage: MediaStorage = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)
    private val events = mutableListOf<String>()

    private val transactionRunner = object : TransactionRunner {
        override suspend fun <T> runInTransaction(block: suspend () -> T): T {
            events.add("tx_start")
            val result = block()
            events.add("tx_commit")
            return result
        }
    }

    private fun sampleLoc(id: String, pathIds: String, photoPath: String?) = Location(
        id = id,
        name = id,
        locationType = LocationType.ROOM,
        depth = 0,
        pathIds = pathIds,
        fullPathName = id,
        photoPath = photoPath,
        createdAt = 1L,
        updatedAt = 1L
    )

    @Test
    fun `collects all subtree and item photo paths before DB delete and deletes files strictly after commit`() = runTest {
        val root = sampleLoc("loc_1", "/loc_1", "media/locations/root.webp")
        val child = sampleLoc("loc_2", "/loc_1/loc_2", "media/locations/child.webp")

        coEvery { locationRepository.getLocationById("loc_1") } returns root
        coEvery { locationRepository.getDescendantsByPathPrefix("/loc_1") } answers {
            events.add("collect_locations")
            listOf(root, child)
        }
        coEvery { locationRepository.getLocationPhotoPathsInTree("/loc_1") } answers {
            events.add("collect_location_photos")
            listOf("media/locations/root.webp", "media/locations/child.webp", "media/locations/soft_deleted_child.webp")
        }
        coEvery { itemRepository.countItemsInLocationTree("/loc_1") } returns 3
        coEvery { itemRepository.getAllPhotoPathsForLocationTree("/loc_1") } answers {
            events.add("collect_item_photos")
            listOf("media/items/a.webp", "media/items/b.webp")
        }
        coEvery { itemRepository.getCoverPhotoPathsForLocationTree("/loc_1") } answers {
            events.add("collect_cover_photos")
            listOf("media/items/b.webp", "media/items/cover_only.webp")
        }
        coEvery { locationRepository.hardDeleteByPathPrefix("/loc_1") } answers {
            events.add("db_delete")
        }
        coEvery { mediaStorage.deleteFiles(any()) } answers {
            events.add("media_delete")
        }

        val useCase = DeleteLocationCascadeUseCase(
            locationRepository,
            itemRepository,
            mediaStorage,
            transactionRunner,
            logger
        )
        val result = useCase("loc_1")

        assertTrue(result is AppResult.Success)
        val data = (result as AppResult.Success).data
        assertEquals(2, data.deletedLocationCount)
        assertEquals(3, data.deletedItemCount)
        assertEquals(6, data.cleanedPhotoCount)

        assertEquals(
            listOf(
                "tx_start",
                "collect_locations",
                "collect_location_photos",
                "collect_item_photos",
                "collect_cover_photos",
                "db_delete",
                "tx_commit",
                "media_delete"
            ),
            events
        )

        coVerify(exactly = 1) {
            mediaStorage.deleteFiles(
                match { paths ->
                    paths.toSet() == setOf(
                        "media/locations/root.webp",
                        "media/locations/child.webp",
                        "media/locations/soft_deleted_child.webp",
                        "media/items/a.webp",
                        "media/items/b.webp",
                        "media/items/cover_only.webp"
                    )
                }
            )
        }
        coVerifyOrder {
            locationRepository.hardDeleteByPathPrefix("/loc_1")
            mediaStorage.deleteFiles(any())
        }
    }

    @Test
    fun `does not delete any files when database transaction fails`() = runTest {
        val root = sampleLoc("loc_1", "/loc_1", "media/locations/root.webp")
        coEvery { locationRepository.getLocationById("loc_1") } returns root
        coEvery { locationRepository.getDescendantsByPathPrefix("/loc_1") } returns listOf(root)
        coEvery { locationRepository.getLocationPhotoPathsInTree("/loc_1") } returns listOf("media/locations/root.webp")
        coEvery { itemRepository.getAllPhotoPathsForLocationTree("/loc_1") } returns listOf("media/items/a.webp")
        coEvery { itemRepository.getCoverPhotoPathsForLocationTree("/loc_1") } returns emptyList()
        coEvery { locationRepository.hardDeleteByPathPrefix("/loc_1") } throws IllegalStateException("sqlite busy")

        val useCase = DeleteLocationCascadeUseCase(
            locationRepository,
            itemRepository,
            mediaStorage,
            transactionRunner,
            logger
        )
        val result = useCase("loc_1")

        assertTrue(result is AppResult.Error)
        coVerify(exactly = 0) { mediaStorage.deleteFiles(any()) }
    }

    @Test
    fun `still succeeds and logs warning when media cleanup fails after DB commit`() = runTest {
        val root = sampleLoc("loc_1", "/loc_1", "media/locations/missing.webp")
        coEvery { locationRepository.getLocationById("loc_1") } returns root
        coEvery { locationRepository.getDescendantsByPathPrefix("/loc_1") } returns listOf(root)
        coEvery { locationRepository.getLocationPhotoPathsInTree("/loc_1") } returns listOf("media/locations/missing.webp")
        coEvery { itemRepository.countItemsInLocationTree("/loc_1") } returns 0
        coEvery { itemRepository.getAllPhotoPathsForLocationTree("/loc_1") } returns emptyList()
        coEvery { itemRepository.getCoverPhotoPathsForLocationTree("/loc_1") } returns emptyList()
        coEvery { mediaStorage.deleteFiles(any()) } throws RuntimeException("file missing on disk")

        val useCase = DeleteLocationCascadeUseCase(
            locationRepository,
            itemRepository,
            mediaStorage,
            transactionRunner,
            logger
        )
        val result = useCase("loc_1")

        assertTrue(result is AppResult.Success)
        coVerify(exactly = 1) { logger.w(any(), any(), any()) }
    }

    @Test
    fun `returns LocationNotFound when location does not exist`() = runTest {
        coEvery { locationRepository.getLocationById("missing") } returns null

        val useCase = DeleteLocationCascadeUseCase(
            locationRepository,
            itemRepository,
            mediaStorage,
            transactionRunner,
            logger
        )
        val result = useCase("missing")

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is LocationError.LocationNotFound)
        coVerify(exactly = 0) { locationRepository.hardDeleteByPathPrefix(any()) }
        coVerify(exactly = 0) { mediaStorage.deleteFiles(any()) }
    }

    @Test
    fun `skips media deletion when no photos exist in subtree`() = runTest {
        val root = sampleLoc("loc_1", "/loc_1", null)
        coEvery { locationRepository.getLocationById("loc_1") } returns root
        coEvery { locationRepository.getDescendantsByPathPrefix("/loc_1") } returns listOf(root)
        coEvery { locationRepository.getLocationPhotoPathsInTree("/loc_1") } returns listOf("  ")
        coEvery { itemRepository.countItemsInLocationTree("/loc_1") } returns 0
        coEvery { itemRepository.getAllPhotoPathsForLocationTree("/loc_1") } returns emptyList()
        coEvery { itemRepository.getCoverPhotoPathsForLocationTree("/loc_1") } returns emptyList()

        val useCase = DeleteLocationCascadeUseCase(
            locationRepository,
            itemRepository,
            mediaStorage,
            transactionRunner,
            logger
        )
        val result = useCase("loc_1")

        assertTrue(result is AppResult.Success)
        assertEquals(0, (result as AppResult.Success).data.cleanedPhotoCount)
        coVerify(exactly = 0) { mediaStorage.deleteFiles(any()) }
    }
}
