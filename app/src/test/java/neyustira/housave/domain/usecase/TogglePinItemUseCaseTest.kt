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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TogglePinItemUseCaseTest {

    private val itemRepository: ItemRepository = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)

    @Test
    fun `pins unpinned item and sets pinnedAt`() = runTest {
        val unpinned = Item(
            id = "item-1",
            locationId = "loc-1",
            name = "Passport",
            isPinned = false,
            pinnedAt = null,
            createdAt = 10L,
            updatedAt = 10L
        )
        coEvery { itemRepository.getItemById("item-1") } returns unpinned

        val useCase = TogglePinItemUseCase(itemRepository, logger, clock = { 500L })
        val result = useCase("item-1")

        assertTrue(result is AppResult.Success)
        val updated = (result as AppResult.Success).data
        assertTrue(updated.isPinned)
        assertEquals(500L, updated.pinnedAt)
        coVerify(exactly = 1) { itemRepository.updatePinState("item-1", true, 500L, 500L) }
    }

    @Test
    fun `unpins pinned item and clears pinnedAt`() = runTest {
        val pinned = Item(
            id = "item-1",
            locationId = "loc-1",
            name = "Passport",
            isPinned = true,
            pinnedAt = 200L,
            createdAt = 10L,
            updatedAt = 200L
        )
        coEvery { itemRepository.getItemById("item-1") } returns pinned

        val useCase = TogglePinItemUseCase(itemRepository, logger, clock = { 600L })
        val result = useCase("item-1")

        assertTrue(result is AppResult.Success)
        val updated = (result as AppResult.Success).data
        assertFalse(updated.isPinned)
        assertNull(updated.pinnedAt)
        coVerify(exactly = 1) { itemRepository.updatePinState("item-1", false, null, 600L) }
    }

    @Test
    fun `returns ItemNotFound when missing`() = runTest {
        coEvery { itemRepository.getItemById("missing") } returns null
        val useCase = TogglePinItemUseCase(itemRepository, logger)

        val result = useCase("missing")
        assertTrue((result as AppResult.Error).throwable is ItemError.ItemNotFound)
    }
}
