package neyustira.housave.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.model.ItemPhoto
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationHistory
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.model.PhotoType
import neyustira.housave.domain.repository.ExpiryReminderScheduler
import neyustira.housave.domain.repository.HistoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.MediaStorage
import neyustira.housave.domain.repository.TransactionRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveItemUseCaseTest {

    private val itemRepository: ItemRepository = mockk(relaxed = true)
    private val locationRepository: LocationRepository = mockk(relaxed = true)
    private val historyRepository: HistoryRepository = mockk(relaxed = true)
    private val mediaStorage: MediaStorage = mockk(relaxed = true)
    private val expiryReminderScheduler: ExpiryReminderScheduler = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)

    private var transactionCallCount = 0
    private val transactionRunner = object : TransactionRunner {
        override suspend fun <T> runInTransaction(block: suspend () -> T): T {
            transactionCallCount++
            return block()
        }
    }

    private fun makeLocation(id: String, name: String, fullPath: String = name) = Location(
        id = id,
        name = name,
        locationType = LocationType.CONTAINER,
        depth = 1,
        pathIds = "/root/$id",
        fullPathName = fullPath,
        createdAt = 10L,
        updatedAt = 10L
    )

    private fun makeItem(
        id: String = "item-1",
        locationId: String = "loc-1",
        coverPhotoPath: String? = "media/items/old.webp",
        isPinned: Boolean = true,
        pinnedAt: Long? = 50L,
        qrCode: String? = "HS-ITM-AAAAAAAA",
        lastMovedAt: Long? = 100L,
        createdAt: Long = 100L
    ) = Item(
        id = id,
        locationId = locationId,
        name = "Passport",
        coverPhotoPath = coverPhotoPath,
        isPinned = isPinned,
        pinnedAt = pinnedAt,
        qrCode = qrCode,
        lastMovedAt = lastMovedAt,
        createdAt = createdAt,
        updatedAt = 100L
    )

    @Test
    fun `create saves item, normalizes primary cover photo, inserts initial history, and schedules reminder`() = runTest {
        val ids = ArrayDeque(listOf("12345678-aaaa-bbbb-cccc-ddddeeeeffff", "photo-1", "photo-2", "hist-1"))
        val drawer = makeLocation("loc-drawer", "Top Drawer", "Bedroom > Desk > Top Drawer")
        coEvery { locationRepository.getLocationById("loc-drawer") } returns drawer

        val itemSlot = slot<Item>()
        val photosSlot = slot<List<ItemPhoto>>()
        val historySlot = slot<LocationHistory>()
        coEvery { itemRepository.upsertItem(capture(itemSlot)) } returns Unit
        coEvery { itemRepository.replaceItemPhotos(any(), capture(photosSlot)) } returns Unit
        coEvery { historyRepository.insertHistory(capture(historySlot)) } returns Unit

        val useCase = SaveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            mediaStorage = mediaStorage,
            expiryReminderScheduler = expiryReminderScheduler,
            transactionRunner = transactionRunner,
            logger = logger,
            idGenerator = { ids.removeFirst() },
            clock = { 5000L }
        )

        val result = useCase(
            SaveItemParams(
                name = "  Passport  ",
                locationId = "loc-drawer",
                expiryDate = 99999L,
                photos = listOf(
                    SaveItemPhotoInput(filePath = "media/items/a.webp", photoType = PhotoType.ITEM, isPrimary = false),
                    SaveItemPhotoInput(filePath = "media/items/b.webp", photoType = PhotoType.CONTEXT, isPrimary = true)
                )
            )
        )

        assertTrue(result is AppResult.Success)
        assertEquals(1, transactionCallCount)
        val saved = itemSlot.captured
        assertEquals("Passport", saved.name)
        assertEquals("HS-ITM-12345678", saved.qrCode)
        assertEquals("media/items/b.webp", saved.coverPhotoPath)
        assertEquals(5000L, saved.lastMovedAt)
        assertEquals(2, photosSlot.captured.size)
        assertTrue(photosSlot.captured[1].isPrimary)

        val hist = historySlot.captured
        assertNull(hist.fromLocationId)
        assertEquals("loc-drawer", hist.toLocationId)
        assertEquals("Bedroom > Desk > Top Drawer", hist.toLocationSnapshot)

        coVerify(exactly = 1) { expiryReminderScheduler.scheduleForItem(saved.id, 99999L) }
    }

    @Test
    fun `edit with unchanged location preserves metadata, avoids history entry, and deletes removed photo after commit`() = runTest {
        val existing = makeItem(locationId = "loc-1", coverPhotoPath = "media/items/old.webp")
        val existingPhoto = ItemPhoto(
            id = "p-old",
            itemId = "item-1",
            filePath = "media/items/old.webp",
            isPrimary = true,
            createdAt = 100L
        )
        val drawer = makeLocation("loc-1", "Top Drawer", "Bedroom > Top Drawer")
        coEvery { itemRepository.getItemById("item-1") } returns existing
        coEvery { itemRepository.getPhotosForItem("item-1") } returns listOf(existingPhoto)
        coEvery { locationRepository.getLocationById("loc-1") } returns drawer

        val itemSlot = slot<Item>()
        coEvery { itemRepository.upsertItem(capture(itemSlot)) } returns Unit

        val useCase = SaveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            mediaStorage = mediaStorage,
            expiryReminderScheduler = expiryReminderScheduler,
            transactionRunner = transactionRunner,
            logger = logger,
            idGenerator = { "new-photo-id" },
            clock = { 900L }
        )

        val result = useCase(
            SaveItemParams(
                itemId = "item-1",
                name = "Passport Renewed",
                locationId = "loc-1",
                expiryDate = null,
                photos = listOf(SaveItemPhotoInput(filePath = "media/items/new.webp", isPrimary = true))
            )
        )

        assertTrue(result is AppResult.Success)
        val updated = itemSlot.captured
        assertEquals(true, updated.isPinned)
        assertEquals(50L, updated.pinnedAt)
        assertEquals("HS-ITM-AAAAAAAA", updated.qrCode)
        assertEquals(100L, updated.createdAt)
        assertEquals(100L, updated.lastMovedAt)
        assertEquals("media/items/new.webp", updated.coverPhotoPath)

        coVerify(exactly = 0) { historyRepository.insertHistory(any()) }
        coVerifyOrder {
            itemRepository.replaceItemPhotos("item-1", any())
            mediaStorage.deleteFiles(listOf("media/items/old.webp"))
        }
        coVerify(exactly = 1) { expiryReminderScheduler.cancelForItem("item-1") }
    }

    @Test
    fun `edit with changed location updates lastMovedAt and inserts history entry`() = runTest {
        val existing = makeItem(locationId = "loc-1", coverPhotoPath = null)
        val oldLoc = makeLocation("loc-1", "Drawer", "Bedroom > Drawer")
        val newLoc = makeLocation("loc-2", "Safe", "Office > Safe")
        coEvery { itemRepository.getItemById("item-1") } returns existing
        coEvery { itemRepository.getPhotosForItem("item-1") } returns emptyList()
        coEvery { locationRepository.getLocationById("loc-1") } returns oldLoc
        coEvery { locationRepository.getLocationById("loc-2") } returns newLoc

        val itemSlot = slot<Item>()
        val historySlot = slot<LocationHistory>()
        coEvery { itemRepository.upsertItem(capture(itemSlot)) } returns Unit
        coEvery { historyRepository.insertHistory(capture(historySlot)) } returns Unit

        val useCase = SaveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            mediaStorage = mediaStorage,
            expiryReminderScheduler = expiryReminderScheduler,
            transactionRunner = transactionRunner,
            logger = logger,
            idGenerator = { "hist-move" },
            clock = { 1234L }
        )

        val result = useCase(
            SaveItemParams(
                itemId = "item-1",
                name = "Passport",
                locationId = "loc-2"
            )
        )

        assertTrue(result is AppResult.Success)
        assertEquals(1234L, itemSlot.captured.lastMovedAt)
        assertEquals("loc-1", historySlot.captured.fromLocationId)
        assertEquals("Bedroom > Drawer", historySlot.captured.fromLocationSnapshot)
        assertEquals("loc-2", historySlot.captured.toLocationId)
        assertEquals("Office > Safe", historySlot.captured.toLocationSnapshot)
    }

    @Test
    fun `validation rejects blank name, missing location, negative qty, and nonexistent location`() = runTest {
        val useCase = SaveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            mediaStorage = mediaStorage,
            expiryReminderScheduler = expiryReminderScheduler,
            transactionRunner = transactionRunner,
            logger = logger
        )

        val blankName = useCase(SaveItemParams(name = "   ", locationId = "loc-1"))
        assertTrue((blankName as AppResult.Error).throwable is ItemError.BlankName)

        val missingLoc = useCase(SaveItemParams(name = "Keys", locationId = null))
        assertTrue((missingLoc as AppResult.Error).throwable is ItemError.LocationRequired)

        val negativeQty = useCase(SaveItemParams(name = "Keys", locationId = "loc-1", quantity = -1))
        assertTrue((negativeQty as AppResult.Error).throwable is ItemError.InvalidQuantity)

        coEvery { locationRepository.getLocationById("missing") } returns null
        val notFoundLoc = useCase(SaveItemParams(name = "Keys", locationId = "missing"))
        assertTrue((notFoundLoc as AppResult.Error).throwable is ItemError.LocationNotFound)
        coVerify(exactly = 0) { itemRepository.upsertItem(any()) }
    }

    @Test
    fun `does not delete removed photos when transaction fails`() = runTest {
        val existing = makeItem(locationId = "loc-1", coverPhotoPath = "media/items/old.webp")
        coEvery { itemRepository.getItemById("item-1") } returns existing
        coEvery { itemRepository.getPhotosForItem("item-1") } returns emptyList()
        coEvery { locationRepository.getLocationById("loc-1") } returns makeLocation("loc-1", "Drawer")
        coEvery { itemRepository.upsertItem(any()) } throws IllegalStateException("db failure")

        val useCase = SaveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            mediaStorage = mediaStorage,
            expiryReminderScheduler = expiryReminderScheduler,
            transactionRunner = transactionRunner,
            logger = logger
        )

        val result = useCase(
            SaveItemParams(
                itemId = "item-1",
                name = "Passport",
                locationId = "loc-1",
                photos = emptyList()
            )
        )

        assertTrue(result is AppResult.Error)
        coVerify(exactly = 0) { mediaStorage.deleteFiles(any()) }
        coVerify(exactly = 0) { expiryReminderScheduler.scheduleForItem(any(), any()) }
    }

    @Test
    fun `normalizes blank photo paths out and keeps only first primary photo`() = runTest {
        val ids = ArrayDeque(listOf("item-norm", "p1", "p2", "hist-1"))
        coEvery { locationRepository.getLocationById("loc-1") } returns makeLocation("loc-1", "Drawer")

        val itemSlot = slot<Item>()
        val photosSlot = slot<List<ItemPhoto>>()
        coEvery { itemRepository.upsertItem(capture(itemSlot)) } returns Unit
        coEvery { itemRepository.replaceItemPhotos("item-norm", capture(photosSlot)) } returns Unit

        val useCase = SaveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            mediaStorage = mediaStorage,
            expiryReminderScheduler = expiryReminderScheduler,
            transactionRunner = transactionRunner,
            logger = logger,
            idGenerator = { ids.removeFirst() },
            clock = { 1000L }
        )

        val result = useCase(
            SaveItemParams(
                name = "Keys",
                locationId = "loc-1",
                photos = listOf(
                    SaveItemPhotoInput(filePath = "   ", isPrimary = true),
                    SaveItemPhotoInput(filePath = "media/items/first.webp", isPrimary = true),
                    SaveItemPhotoInput(filePath = "media/items/second.webp", isPrimary = true)
                )
            )
        )

        assertTrue(result is AppResult.Success)
        assertEquals(2, photosSlot.captured.size)
        assertEquals("media/items/first.webp", itemSlot.captured.coverPhotoPath)
        assertTrue(photosSlot.captured[0].isPrimary)
        assertTrue(!photosSlot.captured[1].isPrimary)
    }

    @Test
    fun `edit rejects missing item and negative minQuantity`() = runTest {
        coEvery { locationRepository.getLocationById("loc-1") } returns makeLocation("loc-1", "Drawer")
        coEvery { itemRepository.getItemById("missing-item") } returns null

        val useCase = SaveItemUseCase(
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            historyRepository = historyRepository,
            mediaStorage = mediaStorage,
            expiryReminderScheduler = expiryReminderScheduler,
            transactionRunner = transactionRunner,
            logger = logger
        )

        val notFound = useCase(
            SaveItemParams(itemId = "missing-item", name = "Passport", locationId = "loc-1")
        )
        assertTrue((notFound as AppResult.Error).throwable is ItemError.ItemNotFound)

        val badMinQty = useCase(
            SaveItemParams(
                itemId = "item-1",
                name = "Batteries",
                locationId = "loc-1",
                isConsumable = true,
                minQuantity = -2
            )
        )
        assertTrue((badMinQty as AppResult.Error).throwable is ItemError.InvalidQuantity)
    }
}
