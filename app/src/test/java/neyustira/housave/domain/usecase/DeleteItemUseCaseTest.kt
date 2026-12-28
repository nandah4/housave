package neyustira.housave.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.model.ItemPhoto
import neyustira.housave.domain.repository.ExpiryReminderScheduler
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.MediaStorage
import neyustira.housave.domain.repository.TransactionRunner
import org.junit.Assert.assertTrue
import org.junit.Test

class DeleteItemUseCaseTest {

    private val itemRepository: ItemRepository = mockk(relaxed = true)
    private val mediaStorage: MediaStorage = mockk(relaxed = true)
    private val expiryReminderScheduler: ExpiryReminderScheduler = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)

    private val transactionRunner = object : TransactionRunner {
        override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
    }

    @Test
    fun `hard deletes item then cancels reminder and cleans unique media files after commit`() = runTest {
        val item = Item(
            id = "item-1",
            locationId = "loc-1",
            name = "Passport",
            coverPhotoPath = "media/items/cover.webp",
            createdAt = 10L,
            updatedAt = 10L
        )
        val photos = listOf(
            ItemPhoto(id = "p1", itemId = "item-1", filePath = "media/items/cover.webp", isPrimary = true, createdAt = 10L),
            ItemPhoto(id = "p2", itemId = "item-1", filePath = "media/items/context.webp", isPrimary = false, createdAt = 11L)
        )
        coEvery { itemRepository.getItemById("item-1") } returns item
        coEvery { itemRepository.getPhotosForItem("item-1") } returns photos

        val useCase = DeleteItemUseCase(
            itemRepository = itemRepository,
            mediaStorage = mediaStorage,
            expiryReminderScheduler = expiryReminderScheduler,
            transactionRunner = transactionRunner,
            logger = logger
        )

        val result = useCase("item-1")

        assertTrue(result is AppResult.Success)
        coVerifyOrder {
            itemRepository.hardDeleteItem("item-1")
            expiryReminderScheduler.cancelForItem("item-1")
            mediaStorage.deleteFiles(listOf("media/items/cover.webp", "media/items/context.webp"))
        }
    }

    @Test
    fun `does not cancel reminder or delete files when transaction fails`() = runTest {
        val item = Item(
            id = "item-1",
            locationId = "loc-1",
            name = "Passport",
            coverPhotoPath = "media/items/cover.webp",
            createdAt = 10L,
            updatedAt = 10L
        )
        coEvery { itemRepository.getItemById("item-1") } returns item
        coEvery { itemRepository.getPhotosForItem("item-1") } returns emptyList()
        coEvery { itemRepository.hardDeleteItem("item-1") } throws IllegalStateException("db fail")

        val useCase = DeleteItemUseCase(
            itemRepository = itemRepository,
            mediaStorage = mediaStorage,
            expiryReminderScheduler = expiryReminderScheduler,
            transactionRunner = transactionRunner,
            logger = logger
        )

        val result = useCase("item-1")

        assertTrue(result is AppResult.Error)
        coVerify(exactly = 0) { expiryReminderScheduler.cancelForItem(any()) }
        coVerify(exactly = 0) { mediaStorage.deleteFiles(any()) }
    }

    @Test
    fun `returns ItemNotFound when item does not exist`() = runTest {
        coEvery { itemRepository.getItemById("missing") } returns null
        val useCase = DeleteItemUseCase(
            itemRepository = itemRepository,
            mediaStorage = mediaStorage,
            expiryReminderScheduler = expiryReminderScheduler,
            transactionRunner = transactionRunner,
            logger = logger
        )

        val result = useCase("missing")
        assertTrue((result as AppResult.Error).throwable is ItemError.ItemNotFound)
    }
}
