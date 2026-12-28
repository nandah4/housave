package neyustira.housave.feature.item

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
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
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.core.media.ItemMediaHelper
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.model.ItemPhoto
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationHistory
import neyustira.housave.domain.repository.HistoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.usecase.DeleteItemUseCase
import neyustira.housave.domain.usecase.MoveItemResult
import neyustira.housave.domain.usecase.MoveItemUseCase
import neyustira.housave.domain.usecase.TogglePinItemUseCase
import neyustira.housave.domain.usecase.UndoMoveItemUseCase
import neyustira.housave.domain.usecase.UpdateItemStockUseCase
import neyustira.housave.navigation.ItemDetailRoute
import java.io.File
import javax.inject.Inject

data class ItemDetailUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val isNotFound: Boolean = false,
    val itemWithDetails: ItemWithDetails? = null,
    val photos: List<ItemPhoto> = emptyList(),
    val history: List<LocationHistory> = emptyList(),
    val isMovePickerVisible: Boolean = false,
    val isDeleteDialogVisible: Boolean = false,
    val isDeleting: Boolean = false,
    val isMutating: Boolean = false
)

sealed interface ItemDetailAction {
    data object Retry : ItemDetailAction
    data object TogglePin : ItemDetailAction
    data class UpdateQuantity(val quantity: Int) : ItemDetailAction
    data object OpenMovePicker : ItemDetailAction
    data object DismissMovePicker : ItemDetailAction
    data class MoveToLocation(val location: Location) : ItemDetailAction
    data class MoveToLocationById(val locationId: String) : ItemDetailAction
    data class UndoMove(val moveResult: MoveItemResult) : ItemDetailAction
    data object RequestDelete : ItemDetailAction
    data object DismissDeleteDialog : ItemDetailAction
    data object ConfirmDelete : ItemDetailAction
}

enum class ItemDetailFeedback {
    PIN_ADDED,
    PIN_REMOVED,
    PIN_ERROR,
    STOCK_ERROR,
    MOVE_SAME_LOCATION,
    MOVE_ERROR,
    UNDO_UNAVAILABLE,
    UNDO_ERROR,
    DELETE_ERROR
}

sealed interface ItemDetailUiEvent {
    data class ShowFeedback(val feedback: ItemDetailFeedback) : ItemDetailUiEvent
    data class ShowMoveSuccess(val moveResult: MoveItemResult) : ItemDetailUiEvent
    data class ShowUndoSuccess(val restoredLocationName: String) : ItemDetailUiEvent
    data class ItemDeleted(val itemName: String) : ItemDetailUiEvent
}

@HiltViewModel
class ItemDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val itemRepository: ItemRepository,
    private val historyRepository: HistoryRepository,
    private val togglePinItemUseCase: TogglePinItemUseCase,
    private val updateItemStockUseCase: UpdateItemStockUseCase,
    private val moveItemUseCase: MoveItemUseCase,
    private val undoMoveItemUseCase: UndoMoveItemUseCase,
    private val deleteItemUseCase: DeleteItemUseCase,
    private val itemMediaHelper: ItemMediaHelper,
    private val logger: AppLogger
) : ViewModel() {

    private val route: ItemDetailRoute = savedStateHandle.toRoute()
    private val itemId: String = route.itemId

    private val _uiState = MutableStateFlow(ItemDetailUiState())
    val uiState: StateFlow<ItemDetailUiState> = _uiState.asStateFlow()

    private val _events = Channel<ItemDetailUiEvent>(Channel.BUFFERED)
    val events: Flow<ItemDetailUiEvent> = _events.receiveAsFlow()

    private var observingJob: Job? = null
    private val stockUpdateMutex = Mutex()
    private var latestRequestedQuantity: Int? = null
    private var lastPersistedQuantity: Int? = null

    init {
        observeItem()
    }

    fun resolvePhotoFile(relativePath: String?): File? = itemMediaHelper.resolveFile(relativePath)

    fun onAction(action: ItemDetailAction) {
        when (action) {
            ItemDetailAction.Retry -> observeItem()
            ItemDetailAction.TogglePin -> togglePin()
            is ItemDetailAction.UpdateQuantity -> updateQuantity(action.quantity)
            ItemDetailAction.OpenMovePicker -> _uiState.update { it.copy(isMovePickerVisible = true) }
            ItemDetailAction.DismissMovePicker -> _uiState.update { it.copy(isMovePickerVisible = false) }
            is ItemDetailAction.MoveToLocation -> moveItem(action.location)
            is ItemDetailAction.MoveToLocationById -> moveItemToId(action.locationId)
            is ItemDetailAction.UndoMove -> undoMove(action.moveResult)
            ItemDetailAction.RequestDelete -> _uiState.update { it.copy(isDeleteDialogVisible = true) }
            ItemDetailAction.DismissDeleteDialog -> {
                if (!_uiState.value.isDeleting) {
                    _uiState.update { it.copy(isDeleteDialogVisible = false) }
                }
            }
            ItemDetailAction.ConfirmDelete -> deleteItem()
        }
    }

    private fun observeItem() {
        observingJob?.cancel()
        observingJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, hasError = false, isNotFound = false) }
            combine(
                itemRepository.observeItemWithDetailsById(itemId),
                itemRepository.observePhotosForItem(itemId),
                historyRepository.observeHistoryForItem(itemId, limit = HISTORY_LIMIT)
            ) { itemDetails, photos, history ->
                Triple(itemDetails, photos, history)
            }
                .catch { throwable ->
                    logger.e(TAG, "Failed observing item detail item=$itemId", throwable)
                    _uiState.update { it.copy(isLoading = false, hasError = true) }
                }
                .collect { (itemDetails, photos, history) ->
                    if (itemDetails == null) {
                        // Avoid flashing "not found" while a confirmed delete is exiting the screen.
                        if (_uiState.value.isDeleting) return@collect
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                hasError = false,
                                isNotFound = true,
                                itemWithDetails = null,
                                photos = emptyList(),
                                history = emptyList()
                            )
                        }
                    } else {
                        lastPersistedQuantity = itemDetails.item.quantity
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                hasError = false,
                                isNotFound = false,
                                itemWithDetails = itemDetails,
                                photos = photos,
                                history = history
                            )
                        }
                    }
                }
        }
    }

    private fun togglePin() {
        if (_uiState.value.isMutating || _uiState.value.itemWithDetails == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val result = togglePinItemUseCase(itemId)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isMutating = false) }
                    _events.send(
                        ItemDetailUiEvent.ShowFeedback(
                            if (result.data.isPinned) {
                                ItemDetailFeedback.PIN_ADDED
                            } else {
                                ItemDetailFeedback.PIN_REMOVED
                            }
                        )
                    )
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isMutating = false) }
                    _events.send(ItemDetailUiEvent.ShowFeedback(ItemDetailFeedback.PIN_ERROR))
                }
            }
        }
    }

    private fun updateQuantity(quantity: Int) {
        if (_uiState.value.itemWithDetails == null) return
        val clamped = quantity.coerceAtLeast(0)
        latestRequestedQuantity = clamped
        _uiState.update { state ->
            val current = state.itemWithDetails ?: return@update state
            state.copy(itemWithDetails = current.copy(item = current.item.copy(quantity = clamped)))
        }
        viewModelScope.launch {
            stockUpdateMutex.withLock {
                // Coalesce rapid stepper taps so DB writes never land out of order.
                val target = latestRequestedQuantity ?: return@withLock
                val result = updateItemStockUseCase(itemId, target)
                if (latestRequestedQuantity == target) {
                    latestRequestedQuantity = null
                }
                if (result is AppResult.Error) {
                    if (latestRequestedQuantity == null) {
                        val revertQty = lastPersistedQuantity
                        if (revertQty != null) {
                            _uiState.update { state ->
                                val current = state.itemWithDetails ?: return@update state
                                state.copy(itemWithDetails = current.copy(item = current.item.copy(quantity = revertQty)))
                            }
                        }
                    }
                    _events.send(ItemDetailUiEvent.ShowFeedback(ItemDetailFeedback.STOCK_ERROR))
                }
            }
        }
    }

    private fun moveItem(targetLocation: Location) {
        moveItemToId(targetLocation.id)
    }

    private fun moveItemToId(targetLocationId: String) {
        val current = _uiState.value.itemWithDetails ?: return
        _uiState.update { it.copy(isMovePickerVisible = false) }
        if (current.item.locationId == targetLocationId) {
            viewModelScope.launch {
                _events.send(ItemDetailUiEvent.ShowFeedback(ItemDetailFeedback.MOVE_SAME_LOCATION))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val result = moveItemUseCase(itemId, targetLocationId)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isMutating = false) }
                    _events.send(ItemDetailUiEvent.ShowMoveSuccess(result.data))
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isMutating = false) }
                    val feedback = if (result.throwable is ItemError.SameLocation) {
                        ItemDetailFeedback.MOVE_SAME_LOCATION
                    } else {
                        ItemDetailFeedback.MOVE_ERROR
                    }
                    _events.send(ItemDetailUiEvent.ShowFeedback(feedback))
                }
            }
        }
    }

    private fun undoMove(moveResult: MoveItemResult) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val result = undoMoveItemUseCase(moveResult)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isMutating = false) }
                    _events.send(ItemDetailUiEvent.ShowUndoSuccess(moveResult.fromLocationName))
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isMutating = false) }
                    val feedback = if (result.throwable is ItemError.UndoUnavailable) {
                        ItemDetailFeedback.UNDO_UNAVAILABLE
                    } else {
                        ItemDetailFeedback.UNDO_ERROR
                    }
                    _events.send(ItemDetailUiEvent.ShowFeedback(feedback))
                }
            }
        }
    }

    private fun deleteItem() {
        val current = _uiState.value.itemWithDetails ?: return
        if (_uiState.value.isDeleting) return
        val itemName = current.item.name
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true) }
            when (deleteItemUseCase(itemId)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isDeleteDialogVisible = false) }
                    _events.send(ItemDetailUiEvent.ItemDeleted(itemName))
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isDeleting = false, isDeleteDialogVisible = false) }
                    _events.send(ItemDetailUiEvent.ShowFeedback(ItemDetailFeedback.DELETE_ERROR))
                }
            }
        }
    }

    private companion object {
        const val HISTORY_LIMIT = 5
        const val TAG = "[ItemDetail]"
    }
}
