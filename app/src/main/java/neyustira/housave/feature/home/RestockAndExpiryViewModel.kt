package neyustira.housave.feature.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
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
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.model.ItemSort
import neyustira.housave.domain.model.ItemStatusEvaluator
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.usecase.MoveItemResult
import neyustira.housave.domain.usecase.MoveItemUseCase
import neyustira.housave.domain.usecase.UndoMoveItemUseCase
import neyustira.housave.domain.usecase.UpdateItemStockUseCase
import java.io.File
import javax.inject.Inject

enum class RestockTab {
    NEED_TO_BUY,
    EXPIRING_SOON
}

data class RestockAndExpiryUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val selectedTab: RestockTab = RestockTab.NEED_TO_BUY,
    val needToBuyItems: List<ItemWithDetails> = emptyList(),
    val expiringItems: List<ItemWithDetails> = emptyList(),
    val moveTargetItem: ItemWithDetails? = null,
    val todayUtcMidnightEpochMs: Long = DateFormatter.todayUtcMidnightEpochMs()
)

sealed interface RestockAndExpiryAction {
    data object Retry : RestockAndExpiryAction
    data class SelectTab(val tab: RestockTab) : RestockAndExpiryAction
    data class UpdateItemQuantity(val itemId: String, val quantity: Int) : RestockAndExpiryAction
    data class OpenMovePicker(val itemWithDetails: ItemWithDetails) : RestockAndExpiryAction
    data object DismissMovePicker : RestockAndExpiryAction
    data object PrepareScanMove : RestockAndExpiryAction
    data class MoveItemToLocation(val location: Location) : RestockAndExpiryAction
    data class MovePendingItemToLocationById(val locationId: String) : RestockAndExpiryAction
    data class UndoMove(val moveResult: MoveItemResult) : RestockAndExpiryAction
}

sealed interface RestockAndExpiryUiEvent {
    data class ShowFeedback(val feedback: HomeFeedback) : RestockAndExpiryUiEvent
    data class ShowMoveSuccess(val moveResult: MoveItemResult) : RestockAndExpiryUiEvent
    data class ShowUndoSuccess(val restoredLocationName: String) : RestockAndExpiryUiEvent
}

@HiltViewModel
class RestockAndExpiryViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val itemRepository: ItemRepository,
    private val moveItemUseCase: MoveItemUseCase,
    private val undoMoveItemUseCase: UndoMoveItemUseCase,
    private val updateItemStockUseCase: UpdateItemStockUseCase,
    private val itemMediaHelper: ItemMediaHelper,
    private val dispatchers: DispatcherProvider,
    private val logger: AppLogger
) : ViewModel() {

    internal var todayUtcMidnightProvider: () -> Long = { DateFormatter.todayUtcMidnightEpochMs() }

    private val initialTabIndex = savedStateHandle.get<Int>(ARG_INITIAL_TAB) ?: 0
    private val optimisticQuantities = MutableStateFlow<Map<String, Int>>(emptyMap())

    private val _uiState = MutableStateFlow(
        RestockAndExpiryUiState(
            selectedTab = if (initialTabIndex == 1) RestockTab.EXPIRING_SOON else RestockTab.NEED_TO_BUY
        )
    )
    val uiState: StateFlow<RestockAndExpiryUiState> = _uiState.asStateFlow()

    private val _events = Channel<RestockAndExpiryUiEvent>(Channel.BUFFERED)
    val events: Flow<RestockAndExpiryUiEvent> = _events.receiveAsFlow()

    private var observeJob: Job? = null
    private val stockMutexes = mutableMapOf<String, Mutex>()
    private val latestRequestedQuantities = mutableMapOf<String, Int>()

    init {
        observeLists()
    }

    fun resolvePhotoFile(relativePath: String?): File? = itemMediaHelper.resolveFile(relativePath)

    fun onAction(action: RestockAndExpiryAction) {
        when (action) {
            RestockAndExpiryAction.Retry -> observeLists()
            is RestockAndExpiryAction.SelectTab -> {
                _uiState.update { it.copy(selectedTab = action.tab) }
            }
            is RestockAndExpiryAction.UpdateItemQuantity -> {
                updateItemQuantity(action.itemId, action.quantity)
            }
            is RestockAndExpiryAction.OpenMovePicker -> {
                _uiState.update { it.copy(moveTargetItem = action.itemWithDetails) }
            }
            RestockAndExpiryAction.DismissMovePicker -> {
                _uiState.update { it.copy(moveTargetItem = null) }
            }
            RestockAndExpiryAction.PrepareScanMove -> {
                val target = _uiState.value.moveTargetItem ?: return
                savedStateHandle[KEY_PENDING_SCAN_ITEM_ID] = target.item.id
                savedStateHandle[KEY_PENDING_SCAN_FROM_LOCATION_ID] = target.item.locationId
                _uiState.update { it.copy(moveTargetItem = null) }
            }
            is RestockAndExpiryAction.MoveItemToLocation -> moveItem(action.location)
            is RestockAndExpiryAction.MovePendingItemToLocationById -> movePendingScanItem(action.locationId)
            is RestockAndExpiryAction.UndoMove -> undoMove(action.moveResult)
        }
    }

    private fun observeLists() {
        observeJob?.cancel()
        val todayUtc = todayUtcMidnightProvider()
        val expiringUntilUtc = ItemStatusEvaluator.expiringUntilEpochMs(todayUtc)

        _uiState.update {
            it.copy(
                isLoading = true,
                hasError = false,
                todayUtcMidnightEpochMs = todayUtc
            )
        }

        observeJob = viewModelScope.launch(dispatchers.main) {
            combine(
                itemRepository.observeLowStockItems(),
                itemRepository.observeExpiringItems(expiringUntilUtc),
                optimisticQuantities
            ) { lowStock, expiring, overrides ->
                val patchedLowStock = applyQuantityOverrides(lowStock, overrides)
                    .filter { ItemStatusEvaluator.needsRestock(it.item) }
                val patchedExpiring = ItemStatusEvaluator.sortItems(
                    items = applyQuantityOverrides(expiring, overrides),
                    sort = ItemSort.EXPIRY_SOONEST
                )
                patchedLowStock to patchedExpiring
            }
                .catch { throwable ->
                    logger.e(TAG, "Failed observing restock and expiry lists", throwable)
                    _uiState.update { it.copy(isLoading = false, hasError = true) }
                }
                .collect { (needToBuy, expiring) ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            hasError = false,
                            needToBuyItems = needToBuy,
                            expiringItems = expiring,
                            todayUtcMidnightEpochMs = todayUtc
                        )
                    }
                }
        }
    }

    private fun updateItemQuantity(itemId: String, requestedQuantity: Int) {
        val clamped = requestedQuantity.coerceAtLeast(0)
        latestRequestedQuantities[itemId] = clamped
        optimisticQuantities.update { it + (itemId to clamped) }

        val mutex = synchronized(stockMutexes) {
            stockMutexes.getOrPut(itemId) { Mutex() }
        }
        viewModelScope.launch(dispatchers.main) {
            mutex.withLock {
                val target = latestRequestedQuantities[itemId] ?: return@withLock
                val result = updateItemStockUseCase(itemId, target)
                if (latestRequestedQuantities[itemId] == target) {
                    latestRequestedQuantities.remove(itemId)
                    optimisticQuantities.update { it - itemId }
                }
                if (result is AppResult.Error) {
                    logger.w(TAG, "Failed updating stock item=$itemId", result.throwable)
                    _events.send(RestockAndExpiryUiEvent.ShowFeedback(HomeFeedback.STOCK_ERROR))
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
                _events.send(RestockAndExpiryUiEvent.ShowFeedback(HomeFeedback.MOVE_SAME_LOCATION))
            }
            return
        }

        viewModelScope.launch(dispatchers.main) {
            when (val result = moveItemUseCase(itemId, targetLocationId)) {
                is AppResult.Success -> {
                    _events.send(RestockAndExpiryUiEvent.ShowMoveSuccess(result.data))
                }
                is AppResult.Error -> {
                    val feedback = if (result.throwable is ItemError.SameLocation) {
                        HomeFeedback.MOVE_SAME_LOCATION
                    } else {
                        HomeFeedback.MOVE_ERROR
                    }
                    _events.send(RestockAndExpiryUiEvent.ShowFeedback(feedback))
                }
            }
        }
    }

    private fun undoMove(moveResult: MoveItemResult) {
        viewModelScope.launch(dispatchers.main) {
            when (val result = undoMoveItemUseCase(moveResult)) {
                is AppResult.Success -> {
                    _events.send(RestockAndExpiryUiEvent.ShowUndoSuccess(moveResult.fromLocationName))
                }
                is AppResult.Error -> {
                    val feedback = if (result.throwable is ItemError.UndoUnavailable) {
                        HomeFeedback.UNDO_UNAVAILABLE
                    } else {
                        HomeFeedback.UNDO_ERROR
                    }
                    _events.send(RestockAndExpiryUiEvent.ShowFeedback(feedback))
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

    private companion object {
        const val ARG_INITIAL_TAB = "initialTab"
        const val KEY_PENDING_SCAN_ITEM_ID = "pending_scan_move_item_id"
        const val KEY_PENDING_SCAN_FROM_LOCATION_ID = "pending_scan_move_from_location_id"
        const val TAG = "[RestockExpiry]"
    }
}
