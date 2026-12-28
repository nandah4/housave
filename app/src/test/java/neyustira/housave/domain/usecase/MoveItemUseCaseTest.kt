package neyustira.housave.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationHistory
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.repository.HistoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.TransactionRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveItemUseCaseTest {

    private val itemRepository: ItemRepository = mockk(relaxed = true)
    private val locationRepository: LocationRepository = mockk(relaxed = true)
    private val historyRepository: HistoryRepository = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)

    private var transactionCallCount = 0
    private val transactionRunner = object : TransactionRunner {
        override suspend fun <T> runInTransaction(block: suspend () -> T): T {
            transactionCallCount++
            return block()
        }
    }

    private fun makeLocation(id: String, name: String, fullPath: String) = Location(
        id = id,
        name = name,
        locationType = LocationType.CONTAINER,
        depth = 1,
        pathIds = "/r/$id",
        fullPathName = fullPath,
        createdAt = 10L,
        updatedAt = 10L
    )

    private fun makeItem(locationId: String = "loc-a", lastMovedAt: Long? = 100L) = Item(
        id = "item-1",
        locationId = locationId,
        name = "Spare Keys",
        lastMovedAt = lastMovedAt,
        createdAt = 50L,
        updatedAt = 100L
    )

    @Test
    fun `moves item atomically and records history snapshot`() = runTest {
        val item = makeItem(locationId = "loc-a", lastMovedAt = 100L)
        val origin = makeLocation("loc-a", "Nightstand", "Bedroom > Nightstand")
        val target = makeLocation("loc-b", "Key Bowl", "Hallway > Entry Table > Key Bowl")

        coEvery { itemRepository.getItemById("item-1") } returns item
        coEvery { locationRepository.getLocationById("loc-a") } returns origin
        coEvery { locationRepository.getLocationById("loc-b") } returns target

        val itemSlot = slot<Item>()
        val historySlot = slot<LocationHistory>()
        coEvery { itemRepository.upsertItem(capture(itemSlot)) } returns Unit
        coEvery { historyRepository.insertHistory(capture(historySlot)) } returns Unit

        val useCase = MoveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            transactionRunner = transactionRunner,
            logger = logger,
            idGenerator = { "hist-42" },
            clock = { 9000L }
        )

        val result = useCase("item-1", "loc-b", "  Moved after trip  ")

        assertTrue(result is AppResult.Success)
        assertEquals(1, transactionCallCount)
        val moveResult = (result as AppResult.Success).data
        assertEquals("hist-42", moveResult.historyId)
        assertEquals("loc-a", moveResult.fromLocationId)
        assertEquals("Bedroom > Nightstand", moveResult.fromLocationName)
        assertEquals("loc-b", moveResult.toLocationId)
        assertEquals("Hallway > Entry Table > Key Bowl", moveResult.toLocationName)
        assertEquals(100L, moveResult.previousLastMovedAt)

        assertEquals("loc-b", itemSlot.captured.locationId)
        assertEquals(9000L, itemSlot.captured.lastMovedAt)
        assertEquals(9000L, itemSlot.captured.updatedAt)

        assertEquals("Moved after trip", historySlot.captured.moveNote)
        assertEquals("Bedroom > Nightstand", historySlot.captured.fromLocationSnapshot)
        assertEquals("Hallway > Entry Table > Key Bowl", historySlot.captured.toLocationSnapshot)
    }

    @Test
    fun `rejects SameLocation, ItemNotFound, and LocationNotFound`() = runTest {
        val useCase = MoveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            transactionRunner = transactionRunner,
            logger = logger
        )

        coEvery { itemRepository.getItemById("missing") } returns null
        val missingItem = useCase("missing", "loc-b")
        assertTrue((missingItem as AppResult.Error).throwable is ItemError.ItemNotFound)

        val item = makeItem(locationId = "loc-a")
        coEvery { itemRepository.getItemById("item-1") } returns item
        coEvery { locationRepository.getLocationById("missing-loc") } returns null
        val missingLoc = useCase("item-1", "missing-loc")
        assertTrue((missingLoc as AppResult.Error).throwable is ItemError.LocationNotFound)

        coEvery { locationRepository.getLocationById("loc-a") } returns makeLocation("loc-a", "A", "Room > A")
        val sameLoc = useCase("item-1", "loc-a")
        assertTrue((sameLoc as AppResult.Error).throwable is ItemError.SameLocation)

        coVerify(exactly = 0) { itemRepository.upsertItem(any()) }
        coVerify(exactly = 0) { historyRepository.insertHistory(any()) }
    }
}
