package neyustira.housave.feature.home

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.core.media.ItemMediaHelper
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemStatusEvaluator
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.usecase.MoveItemUseCase
import neyustira.housave.domain.usecase.UndoMoveItemUseCase
import neyustira.housave.domain.usecase.UpdateItemStockUseCase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class RestockAndExpiryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dispatchers = object : DispatcherProvider {
        override val io: CoroutineDispatcher = testDispatcher
        override val default: CoroutineDispatcher = testDispatcher
        override val main: CoroutineDispatcher = testDispatcher
        override val mainImmediate: CoroutineDispatcher = testDispatcher
    }

    private val todayUtc = LocalDate.of(2026, 4, 10)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    private fun dayOffset(days: Long): Long =
        LocalDate.of(2026, 4, 10)
            .plusDays(days)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

    private val lowSoap = ItemWithDetails(
        item = Item(
            id = "soap-1",
            locationId = "loc-1",
            name = "Dish Soap",
            quantity = 1,
            minQuantity = 2,
            isConsumable = true,
            createdAt = 1L,
            updatedAt = 10L
        ),
        locationName = "Kitchen",
        locationFullPath = "Kitchen",
        locationPathIds = "/loc-1"
    )
    private val milkLater = ItemWithDetails(
        item = Item(
            id = "milk-1",
            locationId = "loc-1",
            name = "Milk",
            isConsumable = true,
            quantity = 2,
            minQuantity = 1,
            expiryDate = dayOffset(12),
            createdAt = 1L,
            updatedAt = 10L
        ),
        locationName = "Kitchen",
        locationFullPath = "Kitchen",
        locationPathIds = "/loc-1"
    )
    private val medsSoon = ItemWithDetails(
        item = Item(
            id = "med-1",
            locationId = "loc-2",
            name = "Eye Drops",
            isConsumable = true,
            quantity = 1,
            minQuantity = 1,
            expiryDate = dayOffset(2),
            createdAt = 1L,
            updatedAt = 10L
        ),
        locationName = "Bathroom",
        locationFullPath = "Bathroom",
        locationPathIds = "/loc-2"
    )

    private val lowStockFlow = MutableStateFlow(listOf(lowSoap, medsSoon))
    private val expiringFlow = MutableStateFlow(listOf(milkLater, medsSoon))

    private val itemRepository: ItemRepository = mockk()
    private val moveItemUseCase: MoveItemUseCase = mockk()
    private val undoMoveItemUseCase: UndoMoveItemUseCase = mockk()
    private val updateItemStockUseCase: UpdateItemStockUseCase = mockk()
    private val itemMediaHelper: ItemMediaHelper = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { itemRepository.observeLowStockItems() } returns lowStockFlow
        every { itemRepository.observeExpiringItems(any()) } returns expiringFlow
        every { itemMediaHelper.resolveFile(any()) } returns null
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(initialTab: Int = 0): RestockAndExpiryViewModel {
        val handle = SavedStateHandle(mapOf("initialTab" to initialTab))
        return RestockAndExpiryViewModel(
            savedStateHandle = handle,
            itemRepository = itemRepository,
            moveItemUseCase = moveItemUseCase,
            undoMoveItemUseCase = undoMoveItemUseCase,
            updateItemStockUseCase = updateItemStockUseCase,
            itemMediaHelper = itemMediaHelper,
            dispatchers = dispatchers,
            logger = logger
        ).also {
            it.todayUtcMidnightProvider = { todayUtc }
            it.onAction(RestockAndExpiryAction.Retry)
        }
    }

    @Test
    fun `initialTab route argument selects expected starting tab`() = runTest {
        val buyVm = createViewModel(initialTab = 0)
        advanceUntilIdle()
        assertEquals(RestockTab.NEED_TO_BUY, buyVm.uiState.value.selectedTab)

        val expiringVm = createViewModel(initialTab = 1)
        advanceUntilIdle()
        assertEquals(RestockTab.EXPIRING_SOON, expiringVm.uiState.value.selectedTab)
    }

    @Test
    fun `expiring soon tab is sorted soonest first`() = runTest {
        val viewModel = createViewModel(initialTab = 1)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(
            listOf("med-1", "milk-1"),
            viewModel.uiState.value.expiringItems.map { it.item.id }
        )
        verify {
            itemRepository.observeExpiringItems(ItemStatusEvaluator.expiringUntilEpochMs(todayUtc))
        }
    }

    @Test
    fun `incrementing stock above minQuantity removes item from need to buy live`() = runTest {
        coEvery { updateItemStockUseCase("soap-1", 3) } answers {
            lowStockFlow.value = listOf(medsSoon)
            AppResult.Success(lowSoap.item.copy(quantity = 3))
        }

        val viewModel = createViewModel(initialTab = 0)
        advanceUntilIdle()
        assertEquals(listOf("soap-1", "med-1"), viewModel.uiState.value.needToBuyItems.map { it.item.id })

        viewModel.onAction(RestockAndExpiryAction.UpdateItemQuantity("soap-1", 3))
        advanceUntilIdle()

        assertEquals(listOf("med-1"), viewModel.uiState.value.needToBuyItems.map { it.item.id })
    }

    @Test
    fun `stock update failure rolls back optimistic removal and emits feedback`() = runTest {
        coEvery {
            updateItemStockUseCase("soap-1", 5)
        } returns AppResult.Error(IllegalStateException("write error"))

        val viewModel = createViewModel(initialTab = 0)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(RestockAndExpiryAction.UpdateItemQuantity("soap-1", 5))
            advanceUntilIdle()

            assertEquals(RestockAndExpiryUiEvent.ShowFeedback(HomeFeedback.STOCK_ERROR), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        assertTrue(viewModel.uiState.value.needToBuyItems.any { it.item.id == "soap-1" && it.item.quantity == 1 })
    }
}
