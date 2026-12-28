package neyustira.housave.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.repository.ItemRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateItemStockUseCaseTest {

    private val itemRepository: ItemRepository = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)

    @Test
    fun `clamps negative stock to zero`() = runTest {
        val item = Item(
            id = "item-1",
            locationId = "loc-1",
            name = "Batteries",
            quantity = 1,
            isConsumable = true,
            createdAt = 10L,
            updatedAt = 10L
        )
        coEvery { itemRepository.getItemById("item-1") } returns item

        val useCase = UpdateItemStockUseCase(itemRepository, logger, clock = { 800L })
        val result = useCase("item-1", -5)

        assertTrue(result is AppResult.Success)
        val updated = (result as AppResult.Success).data
        assertEquals(0, updated.quantity)
        assertEquals(800L, updated.updatedAt)
        coVerify(exactly = 1) { itemRepository.updateStock("item-1", 0, 800L) }
    }

    @Test
    fun `updates positive stock quantity`() = runTest {
        val item = Item(
            id = "item-1",
            locationId = "loc-1",
            name = "Batteries",
            quantity = 2,
            isConsumable = true,
            createdAt = 10L,
            updatedAt = 10L
        )
        coEvery { itemRepository.getItemById("item-1") } returns item

        val useCase = UpdateItemStockUseCase(itemRepository, logger, clock = { 900L })
        val result = useCase("item-1", 6)

        assertTrue(result is AppResult.Success)
        assertEquals(6, (result as AppResult.Success).data.quantity)
        coVerify(exactly = 1) { itemRepository.updateStock("item-1", 6, 900L) }
    }

    @Test
    fun `returns ItemNotFound when missing`() = runTest {
        coEvery { itemRepository.getItemById("missing") } returns null
        val useCase = UpdateItemStockUseCase(itemRepository, logger)

        val result = useCase("missing", 3)
        assertTrue((result as AppResult.Error).throwable is ItemError.ItemNotFound)
    }
}
