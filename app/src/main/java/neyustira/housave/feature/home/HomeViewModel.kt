package neyustira.housave.feature.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.DateFormatter
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.core.media.ItemMediaHelper
import neyustira.housave.domain.model.Category
import neyustira.housave.domain.model.ExpiryStatus
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.model.ItemFilter
import neyustira.housave.domain.model.ItemSort
import neyustira.housave.domain.model.ItemStatusEvaluator
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.StockStatus
import neyustira.housave.domain.repository.CategoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.usecase.LocationTreeHelper
import neyustira.housave.domain.usecase.MoveItemResult
import neyustira.housave.domain.usecase.MoveItemUseCase
import neyustira.housave.domain.usecase.SearchItemsAndLocationsUseCase
import neyustira.housave.domain.usecase.UndoMoveItemUseCase
import neyustira.housave.domain.usecase.UpdateItemStockUseCase
import java.io.File
import javax.inject.Inject

enum class HomeTab {
    LOCATIONS,
    STUFFS
}

data class HomeRootLocationRow(
    val location: Location,
    val childLocationCount: Int,
    val itemCount: Int
)

data class HomeUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val isSearching: Boolean = false,
    val searchQuery: String = "",
    val shouldFocusSearch: Boolean = false,
    val selectedTab: HomeTab = HomeTab.LOCATIONS,
    val filter: ItemFilter = ItemFilter(),
    val isFilterSheetVisible: Boolean = false,
    val categories: List<Category> = emptyList(),
    val pinnedItems: List<ItemWithDetails> = emptyList(),
    val rootLocations: List<HomeRootLocationRow> = emptyList(),
    val allItems: List<ItemWithDetails> = emptyList(),
    val searchResultItems: List<ItemWithDetails> = emptyList(),
    val matchingLocations: List<Location> = emptyList(),
    val needRestockCount: Int = 0,
    val expiringSoonCount: Int = 0,
    val moveTargetItem: ItemWithDetails? = null,
    val todayUtcMidnightEpochMs: Long = DateFormatter.todayUtcMidnightEpochMs()
) {
    val isSearchOrFilterActive: Boolean
        get() = searchQuery.isNotBlank() || filter.hasActiveFilters || filter.sort != ItemSort.RECENTLY_UPDATED

    val activeFilterCount: Int
        get() = filter.activeFilterCount
}

sealed interface HomeAction {
    data object Retry : HomeAction
    data class SelectTab(val tab: HomeTab) : HomeAction
    data class SearchQueryChanged(val query: String) : HomeAction
    data object ClearSearch : HomeAction
    data object SearchFocusConsumed : HomeAction
    data object OpenFilterSheet : HomeAction
    data object DismissFilterSheet : HomeAction
    data class ApplyFilter(val filter: ItemFilter) : HomeAction
    data object ResetFilters : HomeAction
    data class RemoveCategoryFilter(val categoryId: String) : HomeAction
    data object ClearStockFilter : HomeAction
    data object ClearExpiryFilter : HomeAction
    data object ClearConsumablesOnly : HomeAction
    data class UpdateItemQuantity(val itemId: String, val quantity: Int) : HomeAction
    data class OpenMovePicker(val itemWithDetails: ItemWithDetails) : HomeAction
    data object DismissMovePicker : HomeAction
    data object PrepareScanMove : HomeAction
    data class MoveItemToLocation(val location: Location) : HomeAction
    data class MovePendingItemToLocationById(val locationId: String) : HomeAction
    data class UndoMove(val moveResult: MoveItemResult) : HomeAction
}

enum class HomeFeedback {
    STOCK_ERROR,
    MOVE_SAME_LOCATION,
    MOVE_ERROR,
    UNDO_UNAVAILABLE,
    UNDO_ERROR
}

sealed interface HomeUiEvent {
    data class ShowFeedback(val feedback: HomeFeedback) : HomeUiEvent
    data class ShowMoveSuccess(val moveResult: MoveItemResult) : HomeUiEvent
    data class ShowUndoSuccess(val restoredLocationName: String) : HomeUiEvent
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val itemRepository: ItemRepository,
    private val locationRepository: LocationRepository,
    private val categoryRepository: CategoryRepository,
    private val searchItemsAndLocationsUseCase: SearchItemsAndLocationsUseCase,
    private val moveItemUseCase: MoveItemUseCase,
    private val undoMoveItemUseCase: UndoMoveItemUseCase,
    private val updateItemStockUseCase: UpdateItemStockUseCase,
    private val itemMediaHelper: ItemMediaHelper,
    private val dispatchers: DispatcherProvider,
    private val logger: AppLogger
) : ViewModel() {

    internal var todayUtcMidnightProvider: () -> Long = { DateFormatter.todayUtcMidnightEpochMs() }
    internal var searchDebounceMs: Long = SEARCH_DEBOUNCE_MS

    private val rawQuery = MutableStateFlow("")
    private val activeFilter = MutableStateFlow(ItemFilter())
    private val optimisticQuantities = MutableStateFlow<Map<String, Int>>(emptyMap())

    private val _uiState = MutableStateFlow(
        HomeUiState(
            shouldFocusSearch = savedStateHandle.get<Boolean>(ARG_FOCUS_SEARCH) == true
        )
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _events = Channel<HomeUiEvent>(Channel.BUFFERED)
    val events: Flow<HomeUiEvent> = _events.receiveAsFlow()

    private var dataJob: Job? = null
    private var searchJob: Job? = null
    private var activeSearchQueryJob: Job? = null
    private val stockMutexes = mutableMapOf<String, Mutex>()
    private val latestRequestedQuantities = mutableMapOf<String, Int>()
    private var latestAllItemsSnapshot: List<ItemWithDetails> = emptyList()

    init {
        startObservingHomeData()
    }

    fun resolvePhotoFile(relativePath: String?): File? = itemMediaHelper.resolveFile(relativePath)

    fun onAction(action: HomeAction) {
        when (action) {
            HomeAction.Retry -> startObservingHomeData()
            is HomeAction.SelectTab -> {
                _uiState.update { it.copy(selectedTab = action.tab) }
            }
            is HomeAction.SearchQueryChanged -> {
                rawQuery.value = action.query
                val shouldSearch = isSearchOrFilterNeeded(action.query, activeFilter.value)
                if (!shouldSearch) {
                    activeSearchQueryJob?.cancel()
                    _uiState.update {
                        it.copy(
                            searchQuery = action.query,
                            isSearching = false,
                            searchResultItems = emptyList(),
                            matchingLocations = emptyList()
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            searchQuery = action.query,
                            isSearching = true
                        )
                    }
                }
            }
            HomeAction.ClearSearch -> {
                rawQuery.value = ""
                activeSearchQueryJob?.cancel()
                val currentFilter = activeFilter.value
                if (!isSearchOrFilterNeeded("", currentFilter)) {
                    _uiState.update {
                        it.copy(
                            searchQuery = "",
                            isSearching = false,
                            searchResultItems = emptyList(),
                            matchingLocations = emptyList()
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            searchQuery = "",
                            isSearching = true
                        )
                    }
                    executeSearch("", currentFilter)
                }
            }
            HomeAction.SearchFocusConsumed -> {
                _uiState.update { it.copy(shouldFocusSearch = false) }
            }
            HomeAction.OpenFilterSheet -> {
                _uiState.update { it.copy(isFilterSheetVisible = true) }
            }
            HomeAction.DismissFilterSheet -> {
                _uiState.update { it.copy(isFilterSheetVisible = false) }
            }
            is HomeAction.ApplyFilter -> {
                activeFilter.value = action.filter
                _uiState.update { it.copy(filter = action.filter, isFilterSheetVisible = false) }
            }
            HomeAction.ResetFilters -> {
                val defaultFilter = ItemFilter()
                activeFilter.value = defaultFilter
                if (!isSearchOrFilterNeeded(rawQuery.value, defaultFilter)) {
                    activeSearchQueryJob?.cancel()
                    _uiState.update {
                        it.copy(
                            filter = defaultFilter,
                            isSearching = false,
                            searchResultItems = emptyList(),
                            matchingLocations = emptyList()
                        )
                    }
                } else {
                    _uiState.update { it.copy(filter = defaultFilter) }
                }
            }
            is HomeAction.RemoveCategoryFilter -> {
                val updated = activeFilter.value.copy(
                    categoryIds = activeFilter.value.categoryIds - action.categoryId
                )
                activeFilter.value = updated
                _uiState.update { it.copy(filter = updated) }
            }
            HomeAction.ClearStockFilter -> {
                val updated = activeFilter.value.copy(stockStatus = StockStatus.ALL)
                activeFilter.value = updated
                _uiState.update { it.copy(filter = updated) }
            }
            HomeAction.ClearExpiryFilter -> {
                val updated = activeFilter.value.copy(expiryStatus = ExpiryStatus.ALL)
                activeFilter.value = updated
                _uiState.update { it.copy(filter = updated) }
            }
            HomeAction.ClearConsumablesOnly -> {
                val updated = activeFilter.value.copy(consumablesOnly = false)
                activeFilter.value = updated
                _uiState.update { it.copy(filter = updated) }
            }
            is HomeAction.UpdateItemQuantity -> updateItemQuantity(action.itemId, action.quantity)
            is HomeAction.OpenMovePicker -> {
                _uiState.update { it.copy(moveTargetItem = action.itemWithDetails) }
            }
            HomeAction.DismissMovePicker -> {
                _uiState.update { it.copy(moveTargetItem = null) }
            }
            HomeAction.PrepareScanMove -> {
                val target = _uiState.value.moveTargetItem ?: return
                savedStateHandle[KEY_PENDING_SCAN_ITEM_ID] = target.item.id
                savedStateHandle[KEY_PENDING_SCAN_FROM_LOCATION_ID] = target.item.locationId
                _uiState.update { it.copy(moveTargetItem = null) }
            }
            is HomeAction.MoveItemToLocation -> moveItem(action.location)
            is HomeAction.MovePendingItemToLocationById -> movePendingScanItem(action.locationId)
            is HomeAction.UndoMove -> undoMove(action.moveResult)
        }
    }

    private fun startObservingHomeData() {
        dataJob?.cancel()
        searchJob?.cancel()
        _uiState.update { it.copy(isLoading = true, hasError = false) }

        val baseDataFlow = combine(
            itemRepository.observeAllItemsWithDetails(),
            itemRepository.observePinnedItems(),
            locationRepository.observeAllLocations(),
            categoryRepository.observeAllCategories(),
            optimisticQuantities
        ) { allItems, pinnedItems, allLocations, categories, overrides ->
            HomeBaseBundle(
                allItems = applyQuantityOverrides(allItems, overrides),
                pinnedItems = applyQuantityOverrides(pinnedItems, overrides),
                allLocations = allLocations,
                categories = categories
            )
        }

        dataJob = viewModelScope.launch(dispatchers.main) {
            baseDataFlow
                .catch { throwable ->
                    logger.e(TAG, "Failed observing home data", throwable)
                    _uiState.update { it.copy(isLoading = false, hasError = true) }
                }
                .collect { bundle ->
                    val todayUtc = todayUtcMidnightProvider()
                    latestAllItemsSnapshot = bundle.allItems

                    val directChildCounts = bundle.allLocations
                        .groupingBy { it.parentId }
                        .eachCount()

                    val rootLocations = bundle.allLocations
                        .filter { it.depth == 0 }
                        .map { root ->
                            HomeRootLocationRow(
                                location = root,
                                childLocationCount = directChildCounts[root.id] ?: 0,
                                itemCount = bundle.allItems.count { itemWithDetails ->
                                    LocationTreeHelper.isInsideSubtree(
                                        candidatePathIds = itemWithDetails.locationPathIds,
                                        subtreeRootPathIds = root.pathIds
                                    )
                                }
                            )
                        }

                    val needRestockCount = bundle.allItems.count {
                        ItemStatusEvaluator.needsRestock(it.item)
                    }
                    val expiringSoonCount = bundle.allItems.count {
                        ItemStatusEvaluator.isExpiringWithinDays(
                            expiryDateUtcEpochMs = it.item.expiryDate,
                            todayUtcMidnightEpochMs = todayUtc
                        )
                    }

                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            hasError = false,
                            categories = bundle.categories,
                            pinnedItems = bundle.pinnedItems,
                            rootLocations = rootLocations,
                            allItems = bundle.allItems,
                            needRestockCount = needRestockCount,
                            expiringSoonCount = expiringSoonCount,
                            todayUtcMidnightEpochMs = todayUtc
                        )
                    }

                    // Keep active search or filter views synchronized after DB edits, moves, or stock updates.
                    if (rawQuery.value.isNotBlank() ||
                        activeFilter.value.hasActiveFilters ||
                        activeFilter.value.sort != ItemSort.RECENTLY_UPDATED
                    ) {
                        executeSearch(rawQuery.value, activeFilter.value)
                    }
                }
        }

        searchJob = viewModelScope.launch(dispatchers.main) {
            combine(
                rawQuery.debounce(searchDebounceMs).distinctUntilChanged(),
                activeFilter
            ) { query, filter -> query to filter }
                .flowOn(dispatchers.default)
                .collect { (query, filter) ->
                    val shouldQuery = query.isNotBlank() ||
                        filter.hasActiveFilters ||
                        filter.sort != ItemSort.RECENTLY_UPDATED
                    if (!shouldQuery) {
                        activeSearchQueryJob?.cancel()
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                searchResultItems = emptyList(),
                                matchingLocations = emptyList()
                            )
                        }
                    } else {
                        executeSearch(query, filter)
                    }
                }
        }
    }

    private fun executeSearch(query: String, filter: ItemFilter) {
        activeSearchQueryJob?.cancel()
        activeSearchQueryJob = viewModelScope.launch(dispatchers.main) {
            try {
                val todayUtc = todayUtcMidnightProvider()
                val overrides = optimisticQuantities.value
                val result = searchItemsAndLocationsUseCase(
                    query = query,
                    filter = filter,
                    todayUtcMidnightEpochMs = todayUtc,
                    baseItems = applyQuantityOverrides(latestAllItemsSnapshot, overrides)
                )
                // Re-apply optimistic quantities before re-evaluating filters and sort so
                // stepped consumables immediately enter or leave stock-filtered views.
                val patchedItems = ItemStatusEvaluator.sortItems(
                    items = applyQuantityOverrides(result.items, overrides)
                        .filter {
                            ItemStatusEvaluator.matchesFilter(
                                itemWithDetails = it,
                                filter = filter,
                                todayUtcMidnightEpochMs = todayUtc
                            )
                        },
                    sort = filter.sort
                )
                logger.d(
                    TAG,
                    "Search resolved items=${patchedItems.size} locations=${result.locations.size} " +
                        "filters=${filter.activeFilterCount}"
                )
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        searchResultItems = patchedItems,
                        matchingLocations = result.locations,
                        todayUtcMidnightEpochMs = todayUtc
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (throwable: Throwable) {
                logger.e(TAG, "Search query failed", throwable)
                _uiState.update { it.copy(isSearching = false, hasError = true) }
            }
        }
    }

    private fun isSearchOrFilterNeeded(query: String, filter: ItemFilter): Boolean =
        query.isNotBlank() || filter.hasActiveFilters || filter.sort != ItemSort.RECENTLY_UPDATED

    private fun updateItemQuantity(itemId: String, requestedQuantity: Int) {
        val clamped = requestedQuantity.coerceAtLeast(0)
        latestRequestedQuantities[itemId] = clamped
        optimisticQuantities.update { it + (itemId to clamped) }

        val mutex = synchronized(stockMutexes) {
            stockMutexes.getOrPut(itemId) { Mutex() }
        }
        viewModelScope.launch(dispatchers.main) {
            mutex.withLock {
                // Coalesce rapid taps per item so writes never persist out of order.
                val target = latestRequestedQuantities[itemId] ?: return@withLock
                val result = updateItemStockUseCase(itemId, target)
                if (latestRequestedQuantities[itemId] == target) {
                    latestRequestedQuantities.remove(itemId)
                    optimisticQuantities.update { it - itemId }
                }
                if (result is AppResult.Error) {
                    logger.w(TAG, "Failed updating stock item=$itemId", result.throwable)
                    _events.send(HomeUiEvent.ShowFeedback(HomeFeedback.STOCK_ERROR))
                }
            }
        }
    }

    private fun moveItem(targetLocation: Location) {
        val targetItem = _uiState.value.moveTargetItem ?: return
        _uiState.update { it.copy(moveTargetItem = null) }
        executeMove(targetItem.item.id, targetItem.item.locationId, targetLocation.id)
    }

    private fun movePendingScanItem(targetLocationId: String) {
        val itemId = savedStateHandle.remove<String>(KEY_PENDING_SCAN_ITEM_ID) ?: return
        val fromLocationId = savedStateHandle.remove<String>(KEY_PENDING_SCAN_FROM_LOCATION_ID) ?: return
        executeMove(itemId, fromLocationId, targetLocationId)
    }

    private fun executeMove(itemId: String, currentLocationId: String, targetLocationId: String) {
        if (currentLocationId == targetLocationId) {
            viewModelScope.launch(dispatchers.main) {
                _events.send(HomeUiEvent.ShowFeedback(HomeFeedback.MOVE_SAME_LOCATION))
            }
            return
        }

        viewModelScope.launch(dispatchers.main) {
            when (val result = moveItemUseCase(itemId, targetLocationId)) {
                is AppResult.Success -> {
                    _events.send(HomeUiEvent.ShowMoveSuccess(result.data))
                }
                is AppResult.Error -> {
                    val feedback = if (result.throwable is ItemError.SameLocation) {
                        HomeFeedback.MOVE_SAME_LOCATION
                    } else {
                        HomeFeedback.MOVE_ERROR
                    }
                    _events.send(HomeUiEvent.ShowFeedback(feedback))
                }
            }
        }
    }

    private fun undoMove(moveResult: MoveItemResult) {
        viewModelScope.launch(dispatchers.main) {
            when (val result = undoMoveItemUseCase(moveResult)) {
                is AppResult.Success -> {
                    _events.send(HomeUiEvent.ShowUndoSuccess(moveResult.fromLocationName))
                }
                is AppResult.Error -> {
                    val feedback = if (result.throwable is ItemError.UndoUnavailable) {
                        HomeFeedback.UNDO_UNAVAILABLE
                    } else {
                        HomeFeedback.UNDO_ERROR
                    }
                    _events.send(HomeUiEvent.ShowFeedback(feedback))
                }
            }
        }
    }

    private fun applyQuantityOverrides(
        items: List<ItemWithDetails>,
        overrides: Map<String, Int>
    ): List<ItemWithDetails> {
        if (overrides.isEmpty()) return items
        return items.map { entry ->
            val overrideQty = overrides[entry.item.id] ?: return@map entry
            entry.copy(item = entry.item.copy(quantity = overrideQty))
        }
    }

    private data class HomeBaseBundle(
        val allItems: List<ItemWithDetails>,
        val pinnedItems: List<ItemWithDetails>,
        val allLocations: List<Location>,
        val categories: List<Category>
    )

    private companion object {
        const val ARG_FOCUS_SEARCH = "focusSearch"
        const val KEY_PENDING_SCAN_ITEM_ID = "pending_scan_move_item_id"
        const val KEY_PENDING_SCAN_FROM_LOCATION_ID = "pending_scan_move_from_location_id"
        const val SEARCH_DEBOUNCE_MS = 150L
        const val TAG = "[Home]"
    }
}
