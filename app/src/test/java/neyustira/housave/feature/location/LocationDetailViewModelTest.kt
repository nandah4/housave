package neyustira.housave.feature.location

import androidx.lifecycle.SavedStateHandle
import androidx.navigation.toRoute
import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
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
import neyustira.housave.core.media.LocationMediaHelper
import neyustira.housave.core.qr.LabelExporter
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.usecase.CreateLocationUseCase
import neyustira.housave.domain.usecase.DeleteLocationCascadeUseCase
import neyustira.housave.domain.usecase.GetLocationDeleteSummaryUseCase
import neyustira.housave.domain.usecase.MoveItemResult
import neyustira.housave.domain.usecase.MoveItemUseCase
import neyustira.housave.domain.usecase.UndoMoveItemUseCase
import neyustira.housave.domain.usecase.UpdateItemStockUseCase
import neyustira.housave.domain.usecase.UpdateLocationUseCase
import neyustira.housave.feature.home.HomeFeedback
import neyustira.housave.navigation.LocationDetailRoute
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LocationDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dispatchers = object : DispatcherProvider {
        override val io: CoroutineDispatcher = testDispatcher
        override val default: CoroutineDispatcher = testDispatcher
        override val main: CoroutineDispatcher = testDispatcher
        override val mainImmediate: CoroutineDispatcher = testDispatcher
    }

    private val kitchen = Location(
        id = "loc-1",
        name = "Kitchen",
        locationType = LocationType.ROOM,
        depth = 0,
        pathIds = "/loc-1",
        fullPathName = "Kitchen",
        createdAt = 1L,
        updatedAt = 1L
    )
    private val bedroom = Location(
        id = "loc-2",
        name = "Bedroom",
        locationType = LocationType.ROOM,
        depth = 0,
        pathIds = "/loc-2",
        fullPathName = "Bedroom",
        createdAt = 1L,
        updatedAt = 1L
    )
    private val soapItem = ItemWithDetails(
        item = Item(
            id = "item-1",
            locationId = "loc-1",
            name = "Dish Soap",
            quantity = 2,
            minQuantity = 1,
            isConsumable = true,
            createdAt = 1L,
            updatedAt = 1L
        ),
        locationName = "Kitchen",
        locationFullPath = "Kitchen",
        locationPathIds = "/loc-1"
    )

    private val locationFlow = MutableStateFlow<Location?>(kitchen)
    private val childrenFlow = MutableStateFlow<List<Location>>(emptyList())
    private val itemsFlow = MutableStateFlow(listOf(soapItem))
    private val allLocationsFlow = MutableStateFlow(listOf(kitchen, bedroom))

    private val locationRepository: LocationRepository = mockk()
    private val itemRepository: ItemRepository = mockk()
    private val createLocationUseCase: CreateLocationUseCase = mockk()
    private val updateLocationUseCase: UpdateLocationUseCase = mockk()
    private val getLocationDeleteSummaryUseCase: GetLocationDeleteSummaryUseCase = mockk()
    private val deleteLocationCascadeUseCase: DeleteLocationCascadeUseCase = mockk()
    private val moveItemUseCase: MoveItemUseCase = mockk()
    private val undoMoveItemUseCase: UndoMoveItemUseCase = mockk()
    private val updateItemStockUseCase: UpdateItemStockUseCase = mockk()
    private val locationMediaHelper: LocationMediaHelper = mockk(relaxed = true)
    private val labelExporter: LabelExporter = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockkStatic("androidx.navigation.SavedStateHandleKt")
        every { locationRepository.observeLocationById("loc-1") } returns locationFlow
        every { locationRepository.observeChildLocations("loc-1") } returns childrenFlow
        every { itemRepository.observeItemsByPathPrefix("/loc-1") } returns itemsFlow
        every { locationRepository.observeAllLocations() } returns allLocationsFlow
    }

    @After
    fun tearDown() {
        unmockkStatic("androidx.navigation.SavedStateHandleKt")
        Dispatchers.resetMain()
    }

    private fun createViewModel(): LocationDetailViewModel {
        val handle = SavedStateHandle()
        every { handle.toRoute<LocationDetailRoute>() } returns LocationDetailRoute("loc-1")
        return LocationDetailViewModel(
            savedStateHandle = handle,
            locationRepository = locationRepository,
            itemRepository = itemRepository,
            createLocationUseCase = createLocationUseCase,
            updateLocationUseCase = updateLocationUseCase,
            getLocationDeleteSummaryUseCase = getLocationDeleteSummaryUseCase,
            deleteLocationCascadeUseCase = deleteLocationCascadeUseCase,
            moveItemUseCase = moveItemUseCase,
            undoMoveItemUseCase = undoMoveItemUseCase,
            updateItemStockUseCase = updateItemStockUseCase,
            locationMediaHelper = locationMediaHelper,
            labelExporter = labelExporter,
            dispatchers = dispatchers,
            logger = logger
        )
    }

    @Test
    fun `quantity stepper updates optimistically and persists new value`() = runTest {
        coEvery { updateItemStockUseCase("item-1", 4) } answers {
            itemsFlow.value = listOf(soapItem.copy(item = soapItem.item.copy(quantity = 4)))
            AppResult.Success(soapItem.item.copy(quantity = 4))
        }

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(LocationDetailAction.UpdateItemQuantity("item-1", 4))
        advanceUntilIdle()

        assertEquals(4, viewModel.uiState.value.subtreeItems.first().item.quantity)
        coVerify(exactly = 1) { updateItemStockUseCase("item-1", 4) }
    }

    @Test
    fun `stock update failure rolls back optimistic quantity and emits error feedback`() = runTest {
        coEvery {
            updateItemStockUseCase("item-1", 5)
        } returns AppResult.Error(IllegalStateException("db write failed"))

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(LocationDetailAction.UpdateItemQuantity("item-1", 5))
            advanceUntilIdle()
            assertEquals(
                LocationDetailUiEvent.ShowItemFeedback(HomeFeedback.STOCK_ERROR),
                awaitItem()
            )
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(2, viewModel.uiState.value.subtreeItems.first().item.quantity)
    }

    @Test
    fun `move item emits success event and undo restores previous location`() = runTest {
        val moveResult = MoveItemResult(
            itemId = "item-1",
            historyId = "hist-1",
            fromLocationId = "loc-1",
            fromLocationName = "Kitchen",
            toLocationId = "loc-2",
            toLocationName = "Bedroom",
            previousLastMovedAt = null
        )
        coEvery { moveItemUseCase("item-1", "loc-2") } returns AppResult.Success(moveResult)
        coEvery { undoMoveItemUseCase(moveResult) } returns AppResult.Success(Unit)

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(LocationDetailAction.OpenMovePicker(soapItem))
            assertEquals(soapItem, viewModel.uiState.value.moveTargetItem)

            viewModel.onAction(LocationDetailAction.MoveItemToLocation(bedroom))
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.moveTargetItem)
            assertEquals(LocationDetailUiEvent.ShowMoveSuccess(moveResult), awaitItem())

            viewModel.onAction(LocationDetailAction.UndoMove(moveResult))
            advanceUntilIdle()
            assertEquals(LocationDetailUiEvent.ShowUndoSuccess("Kitchen"), awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `move to same location emits same location feedback without calling use case`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(LocationDetailAction.OpenMovePicker(soapItem))
            viewModel.onAction(LocationDetailAction.MoveItemToLocation(kitchen))
            advanceUntilIdle()

            assertEquals(
                LocationDetailUiEvent.ShowItemFeedback(HomeFeedback.MOVE_SAME_LOCATION),
                awaitItem()
            )
            cancelAndIgnoreRemainingEvents()
        }

        coVerify(exactly = 0) { moveItemUseCase(any(), any()) }
    }

    @Test
    fun `undo unavailable maps to expected feedback`() = runTest {
        val moveResult = MoveItemResult(
            itemId = "item-1",
            historyId = "hist-1",
            fromLocationId = "loc-1",
            fromLocationName = "Kitchen",
            toLocationId = "loc-2",
            toLocationName = "Bedroom",
            previousLastMovedAt = null
        )
        coEvery { undoMoveItemUseCase(moveResult) } returns AppResult.Error(ItemError.UndoUnavailable)

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(LocationDetailAction.UndoMove(moveResult))
            advanceUntilIdle()

            assertEquals(
                LocationDetailUiEvent.ShowItemFeedback(HomeFeedback.UNDO_UNAVAILABLE),
                awaitItem()
            )
            cancelAndIgnoreRemainingEvents()
        }
    }
}
