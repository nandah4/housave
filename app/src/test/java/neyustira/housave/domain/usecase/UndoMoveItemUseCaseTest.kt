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
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.repository.HistoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.TransactionRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoMoveItemUseCaseTest {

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

    @Test
    fun `restores origin location, previousLastMovedAt, and removes history row`() = runTest {
        val currentItem = Item(
            id = "item-1",
            locationId = "loc-b",
            name = "Keys",
            lastMovedAt = 5000L,
            createdAt = 50L,
            updatedAt = 5000L
        )
        val origin = Location(
            id = "loc-a",
            name = "Nightstand",
            locationType = LocationType.FURNITURE,
            depth = 1,
            pathIds = "/r/loc-a",
            fullPathName = "Bedroom > Nightstand",
            createdAt = 10L,
            updatedAt = 10L
        )
        coEvery { itemRepository.getItemById("item-1") } returns currentItem
        coEvery { locationRepository.getLocationById("loc-a") } returns origin

        val itemSlot = slot<Item>()
        coEvery { itemRepository.upsertItem(capture(itemSlot)) } returns Unit

        val useCase = UndoMoveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            transactionRunner = transactionRunner,
            logger = logger,
            clock = { 6000L }
        )

        val result = useCase(
            MoveItemResult(
                itemId = "item-1",
                historyId = "hist-42",
                fromLocationId = "loc-a",
                fromLocationName = "Bedroom > Nightstand",
                toLocationId = "loc-b",
                toLocationName = "Hallway > Bowl",
                previousLastMovedAt = 100L
            )
        )

        assertTrue(result is AppResult.Success)
        assertEquals(1, transactionCallCount)
        assertEquals("loc-a", itemSlot.captured.locationId)
        assertEquals(100L, itemSlot.captured.lastMovedAt)
        assertEquals(6000L, itemSlot.captured.updatedAt)
        coVerify(exactly = 1) { historyRepository.deleteHistoryEntry("hist-42") }
    }

    @Test
    fun `returns UndoUnavailable when origin location was deleted`() = runTest {
        val currentItem = Item(
            id = "item-1",
            locationId = "loc-b",
            name = "Keys",
            lastMovedAt = 5000L,
            createdAt = 50L,
            updatedAt = 5000L
        )
        coEvery { itemRepository.getItemById("item-1") } returns currentItem
        coEvery { locationRepository.getLocationById("loc-deleted") } returns null

        val useCase = UndoMoveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            transactionRunner = transactionRunner,
            logger = logger
        )

        val result = useCase(
            MoveItemResult(
                itemId = "item-1",
                historyId = "hist-42",
                fromLocationId = "loc-deleted",
                fromLocationName = "Old Drawer",
                toLocationId = "loc-b",
                toLocationName = "New Box",
                previousLastMovedAt = 100L
            )
        )

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is ItemError.UndoUnavailable)
        coVerify(exactly = 0) { itemRepository.upsertItem(any()) }
        coVerify(exactly = 0) { historyRepository.deleteHistoryEntry(any()) }
    }

    @Test
    fun `returns UndoUnavailable when item moved again after snapshot`() = runTest {
        val currentItem = Item(
            id = "item-1",
            locationId = "loc-c",
            name = "Keys",
            lastMovedAt = 8000L,
            createdAt = 50L,
            updatedAt = 8000L
        )
        coEvery { itemRepository.getItemById("item-1") } returns currentItem

        val useCase = UndoMoveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            transactionRunner = transactionRunner,
            logger = logger
        )

        val result = useCase(
            MoveItemResult(
                itemId = "item-1",
                historyId = "hist-42",
                fromLocationId = "loc-a",
                fromLocationName = "Old Drawer",
                toLocationId = "loc-b",
                toLocationName = "New Box",
                previousLastMovedAt = 100L
            )
        )

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is ItemError.UndoUnavailable)
        coVerify(exactly = 0) { itemRepository.upsertItem(any()) }
        coVerify(exactly = 0) { historyRepository.deleteHistoryEntry(any()) }
    }

    @Test
    fun `returns UndoUnavailable when fromLocationId is null`() = runTest {
        val currentItem = Item(
            id = "item-1",
            locationId = "loc-b",
            name = "Keys",
            lastMovedAt = 5000L,
            createdAt = 50L,
            updatedAt = 5000L
        )
        coEvery { itemRepository.getItemById("item-1") } returns currentItem

        val useCase = UndoMoveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            transactionRunner = transactionRunner,
            logger = logger
        )

        val result = useCase(
            MoveItemResult(
                itemId = "item-1",
                historyId = "hist-42",
                fromLocationId = null,
                fromLocationName = "",
                toLocationId = "loc-b",
                toLocationName = "New Box",
                previousLastMovedAt = null
            )
        )

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is ItemError.UndoUnavailable)
        coVerify(exactly = 0) { itemRepository.upsertItem(any()) }
        coVerify(exactly = 0) { historyRepository.deleteHistoryEntry(any()) }
    }
}
