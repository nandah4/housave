package neyustira.housave.feature.home

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.core.media.ItemMediaHelper
import neyustira.housave.domain.model.Category
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemFilter
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.model.StockStatus
import neyustira.housave.domain.repository.CategoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.usecase.MoveItemResult
import neyustira.housave.domain.usecase.MoveItemUseCase
import neyustira.housave.domain.usecase.SearchAndFilterResult
import neyustira.housave.domain.usecase.SearchItemsAndLocationsUseCase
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
class HomeViewModelTest {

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

    private val bedroom = Location(
        id = "loc-1",
        name = "Bedroom",
        locationType = LocationType.ROOM,
        depth = 0,
        pathIds = "/loc-1",
        fullPathName = "Bedroom",
        createdAt = 1L,
        updatedAt = 1L
    )
    private val kitchen = Location(
        id = "loc-2",
        name = "Kitchen",
        locationType = LocationType.ROOM,
        depth = 0,
        pathIds = "/loc-2",
        fullPathName = "Kitchen",
        createdAt = 1L,
        updatedAt = 1L
    )
    private val lowSoap = ItemWithDetails(
        item = Item(
            id = "itm-1",
            locationId = "loc-1",
            categoryId = "cat-1",
            name = "Dish Soap",
            quantity = 1,
            minQuantity = 2,
            isConsumable = true,
            expiryDate = todayUtc + (5L * 86_400_000L),
            createdAt = 1L,
            updatedAt = 10L
        ),
        locationName = "Bedroom",
        locationFullPath = "Bedroom",
        locationPathIds = "/loc-1",
        categoryName = "Kitchen"
    )
    private val passport = ItemWithDetails(
        item = Item(
            id = "itm-2",
            locationId = "loc-1",
            name = "Passport",
            isPinned = true,
            isConsumable = false,
            createdAt = 1L,
            updatedAt = 20L
        ),
        locationName = "Bedroom",
        locationFullPath = "Bedroom",
        locationPathIds = "/loc-1"
    )

    private val itemsFlow = MutableStateFlow(listOf(lowSoap, passport))
    private val pinnedFlow = MutableStateFlow(listOf(passport))
    private val locationsFlow = MutableStateFlow(listOf(bedroom, kitchen))
    private val categoriesFlow = MutableStateFlow(
        listOf(Category(id = "cat-1", name = "Kitchen", createdAt = 1L, updatedAt = 1L))
    )

    private val itemRepository: ItemRepository = mockk()
    private val locationRepository: LocationRepository = mockk()
    private val categoryRepository: CategoryRepository = mockk()
    private val searchUseCase: SearchItemsAndLocationsUseCase = mockk()
    private val moveItemUseCase: MoveItemUseCase = mockk()
    private val undoMoveItemUseCase: UndoMoveItemUseCase = mockk()
    private val updateItemStockUseCase: UpdateItemStockUseCase = mockk()
    private val itemMediaHelper: ItemMediaHelper = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { itemRepository.observeAllItemsWithDetails() } returns itemsFlow
        every { itemRepository.observePinnedItems() } returns pinnedFlow
        every { locationRepository.observeAllLocations() } returns locationsFlow
        every { categoryRepository.observeAllCategories() } returns categoriesFlow
        every { itemMediaHelper.resolveFile(any()) } returns null
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(focusSearch: Boolean = false): HomeViewModel {
        val handle = SavedStateHandle(mapOf("focusSearch" to focusSearch))
        return HomeViewModel(
            savedStateHandle = handle,
            itemRepository = itemRepository,
            locationRepository = locationRepository,
            categoryRepository = categoryRepository,
            searchItemsAndLocationsUseCase = searchUseCase,
            moveItemUseCase = moveItemUseCase,
            undoMoveItemUseCase = undoMoveItemUseCase,
            updateItemStockUseCase = updateItemStockUseCase,
            itemMediaHelper = itemMediaHelper,
            dispatchers = dispatchers,
            logger = logger
        ).also {
            it.todayUtcMidnightProvider = { todayUtc }
        }
    }

    @Test
    fun `loads real counts, pinned items, root locations, and focusSearch flag`() = runTest {
        val viewModel = createViewModel(focusSearch = true)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.shouldFocusSearch)
        assertEquals(1, state.needRestockCount)
        assertEquals(1, state.expiringSoonCount)
        assertEquals(listOf("itm-2"), state.pinnedItems.map { it.item.id })
        assertEquals(2, state.rootLocations.size)
        assertEquals(2, state.rootLocations.first { it.location.id == "loc-1" }.itemCount)
        assertEquals(0, state.rootLocations.first { it.location.id == "loc-2" }.itemCount)

        viewModel.onAction(HomeAction.SearchFocusConsumed)
        assertFalse(viewModel.uiState.value.shouldFocusSearch)
    }

    @Test
    fun `debounces search query and applies filter updates`() = runTest {
        coEvery {
            searchUseCase(
                query = "soap",
                filter = any(),
                todayUtcMidnightEpochMs = todayUtc,
                baseItems = any()
            )
        } returns SearchAndFilterResult(items = listOf(lowSoap), locations = emptyList())

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(HomeAction.SearchQueryChanged("s"))
        advanceTimeBy(60L)
        viewModel.onAction(HomeAction.SearchQueryChanged("soap"))
        advanceTimeBy(149L)
        coVerify(exactly = 0) { searchUseCase(any(), any(), any(), any()) }

        advanceTimeBy(50L)
        advanceUntilIdle()

        assertEquals(listOf("itm-1"), viewModel.uiState.value.searchResultItems.map { it.item.id })
        coVerify(exactly = 1) {
            searchUseCase(
                query = "soap",
                filter = ItemFilter(),
                todayUtcMidnightEpochMs = todayUtc,
                baseItems = any()
            )
        }

        val lowFilter = ItemFilter(stockStatus = StockStatus.LOW_STOCK)
        viewModel.onAction(HomeAction.ApplyFilter(lowFilter))
        advanceUntilIdle()
        assertEquals(lowFilter, viewModel.uiState.value.filter)
        assertEquals(1, viewModel.uiState.value.activeFilterCount)
    }

    @Test
    fun `quick move emits snackbar event with undo support`() = runTest {
        val moveResult = MoveItemResult(
            itemId = "itm-1",
            historyId = "h1",
            fromLocationId = "loc-1",
            fromLocationName = "Bedroom",
            toLocationId = "loc-2",
            toLocationName = "Kitchen",
            previousLastMovedAt = null
        )
        coEvery { moveItemUseCase("itm-1", "loc-2") } returns AppResult.Success(moveResult)
        coEvery { undoMoveItemUseCase(moveResult) } returns AppResult.Success(Unit)

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(HomeAction.OpenMovePicker(lowSoap))
            viewModel.onAction(HomeAction.MoveItemToLocation(kitchen))
            advanceUntilIdle()

            val moveEvent = awaitItem()
            assertEquals(HomeUiEvent.ShowMoveSuccess(moveResult), moveEvent)

            viewModel.onAction(HomeAction.UndoMove(moveResult))
            advanceUntilIdle()

            val undoEvent = awaitItem()
            assertEquals(HomeUiEvent.ShowUndoSuccess("Bedroom"), undoEvent)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `typing then clearing within debounce window never leaves isSearching stuck true`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(HomeAction.SearchQueryChanged("so"))
        assertTrue(viewModel.uiState.value.isSearching)
        advanceTimeBy(60L)

        viewModel.onAction(HomeAction.ClearSearch)
        assertFalse(viewModel.uiState.value.isSearching)
        assertEquals("", viewModel.uiState.value.searchQuery)

        advanceTimeBy(250L)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSearching)
        assertTrue(viewModel.uiState.value.searchResultItems.isEmpty())
        coVerify(exactly = 0) { searchUseCase(any(), any(), any(), any()) }

        // Same check via SearchQueryChanged("")
        viewModel.onAction(HomeAction.SearchQueryChanged("k"))
        assertTrue(viewModel.uiState.value.isSearching)
        advanceTimeBy(40L)
        viewModel.onAction(HomeAction.SearchQueryChanged(""))
        assertFalse(viewModel.uiState.value.isSearching)
        advanceTimeBy(250L)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isSearching)
    }

    @Test
    fun `stepper error reverts optimistic quantity and emits stock error feedback`() = runTest {
        coEvery {
            updateItemStockUseCase("itm-1", 4)
        } returns AppResult.Error(IllegalStateException("db write failed"))

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(HomeAction.UpdateItemQuantity("itm-1", 4))
            advanceUntilIdle()

            val event = awaitItem()
            assertEquals(HomeUiEvent.ShowFeedback(HomeFeedback.STOCK_ERROR), event)
            cancelAndIgnoreRemainingEvents()
        }

        val currentQty = viewModel.uiState.value.allItems.first { it.item.id == "itm-1" }.item.quantity
        assertEquals(1, currentQty)
    }
}
