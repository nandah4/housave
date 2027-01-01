package neyustira.housave.feature.location

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.DateFormatter
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.core.media.LocationMediaHelper
import neyustira.housave.core.qr.LabelExporter
import neyustira.housave.core.qr.LabelRenderInput
import android.app.Activity
import kotlinx.coroutines.withContext
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationDeleteSummary
import neyustira.housave.domain.model.LocationError
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.usecase.CreateLocationParams
import neyustira.housave.domain.usecase.CreateLocationUseCase
import neyustira.housave.domain.usecase.DeleteLocationCascadeUseCase
import neyustira.housave.domain.usecase.GetLocationDeleteSummaryUseCase
import neyustira.housave.domain.usecase.LocationTreeHelper
import neyustira.housave.domain.usecase.MoveItemResult
import neyustira.housave.domain.usecase.MoveItemUseCase
import neyustira.housave.domain.usecase.UndoMoveItemUseCase
import neyustira.housave.domain.usecase.UpdateItemStockUseCase
import neyustira.housave.domain.usecase.UpdateLocationParams
import neyustira.housave.domain.usecase.UpdateLocationUseCase
import neyustira.housave.feature.home.HomeFeedback
import neyustira.housave.feature.location.component.AddEditLocationAction
import neyustira.housave.feature.location.component.AddEditLocationState
import neyustira.housave.feature.location.component.LocationFormError
import neyustira.housave.feature.location.component.toLocationFormError
import neyustira.housave.feature.scanner.component.QrLabelFeedback
import neyustira.housave.feature.scanner.component.QrLabelPreviewState
import neyustira.housave.navigation.LocationDetailRoute
import java.io.File
import javax.inject.Inject

enum class LocationDetailTab {
    SUB_LOCATIONS,
    ITEMS
}

data class ChildLocationRowModel(
    val location: Location,
    val childLocationCount: Int,
    val itemCount: Int
)

data class DeleteConfirmationState(
    val isLoading: Boolean = true,
    val summary: LocationDeleteSummary? = null,
    val isDeleting: Boolean = false,
    val hasError: Boolean = false
)

data class LocationDetailUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val isNotFound: Boolean = false,
    val location: Location? = null,
    val breadcrumbs: List<Pair<String, String>> = emptyList(),
    val childLocations: List<ChildLocationRowModel> = emptyList(),
    val subtreeItems: List<ItemWithDetails> = emptyList(),
    val allLocations: List<Location> = emptyList(),
    val selectedTab: LocationDetailTab = LocationDetailTab.SUB_LOCATIONS,
    val editorState: AddEditLocationState? = null,
    val deleteDialog: DeleteConfirmationState? = null,
    val qrPreviewState: QrLabelPreviewState? = null,
    val moveTargetItem: ItemWithDetails? = null,
    val todayUtcMidnightEpochMs: Long = DateFormatter.todayUtcMidnightEpochMs()
)

sealed interface LocationDetailAction {
    data object Retry : LocationDetailAction
    data class SelectTab(val tab: LocationDetailTab) : LocationDetailAction
    data object OpenAddSubLocation : LocationDetailAction
    data object OpenEditLocation : LocationDetailAction
    data class EditorAction(val action: AddEditLocationAction) : LocationDetailAction
    data object RequestDelete : LocationDetailAction
    data object DismissDeleteDialog : LocationDetailAction
    data object ConfirmDelete : LocationDetailAction
    data object OpenQrPreview : LocationDetailAction
    data object DismissQrPreview : LocationDetailAction
    data object SaveQrLabelPng : LocationDetailAction
    data class PrintQrLabelPdf(val activity: Activity) : LocationDetailAction
    data object QrStoragePermissionDenied : LocationDetailAction
    data class UpdateItemQuantity(val itemId: String, val quantity: Int) : LocationDetailAction
    data class OpenMovePicker(val itemWithDetails: ItemWithDetails) : LocationDetailAction
    data object DismissMovePicker : LocationDetailAction
    data object PrepareScanMove : LocationDetailAction
    data class MoveItemToLocation(val location: Location) : LocationDetailAction
    data class MovePendingItemToLocationById(val locationId: String) : LocationDetailAction
    data class UndoMove(val moveResult: MoveItemResult) : LocationDetailAction
}

sealed interface LocationDetailUiEvent {
    data class LocationCreated(val name: String) : LocationDetailUiEvent
    data class LocationUpdated(val name: String) : LocationDetailUiEvent
    data class LocationDeletedAndExit(val name: String) : LocationDetailUiEvent
    data object ShowDeleteError : LocationDetailUiEvent
    data class ShowItemFeedback(val feedback: HomeFeedback) : LocationDetailUiEvent
    data class ShowMoveSuccess(val moveResult: MoveItemResult) : LocationDetailUiEvent
    data class ShowUndoSuccess(val restoredLocationName: String) : LocationDetailUiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LocationDetailViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val locationRepository: LocationRepository,
    private val itemRepository: ItemRepository,
    private val createLocationUseCase: CreateLocationUseCase,
    private val updateLocationUseCase: UpdateLocationUseCase,
    private val getLocationDeleteSummaryUseCase: GetLocationDeleteSummaryUseCase,
    private val deleteLocationCascadeUseCase: DeleteLocationCascadeUseCase,
    private val moveItemUseCase: MoveItemUseCase,
    private val undoMoveItemUseCase: UndoMoveItemUseCase,
    private val updateItemStockUseCase: UpdateItemStockUseCase,
    private val locationMediaHelper: LocationMediaHelper,
    private val labelExporter: LabelExporter,
    private val dispatchers: DispatcherProvider,
    private val logger: AppLogger
) : ViewModel() {

    internal var todayUtcMidnightProvider: () -> Long = { DateFormatter.todayUtcMidnightEpochMs() }

    private val locationId: String = savedStateHandle.toRoute<LocationDetailRoute>().locationId
    private val optimisticQuantities = MutableStateFlow<Map<String, Int>>(emptyMap())

    private val _uiState = MutableStateFlow(LocationDetailUiState())
    val uiState: StateFlow<LocationDetailUiState> = _uiState.asStateFlow()

    private val _events = Channel<LocationDetailUiEvent>(Channel.BUFFERED)
    val events: Flow<LocationDetailUiEvent> = _events.receiveAsFlow()

    private var observeJob: Job? = null
    private val pendingUnsavedPhotos = mutableSetOf<String>()
    private val stockMutexes = mutableMapOf<String, Mutex>()
    private val latestRequestedQuantities = mutableMapOf<String, Int>()

    init {
        observeLocationDetails()
    }

    fun resolvePhotoFile(relativePath: String?): File? = locationMediaHelper.resolveFile(relativePath)

    fun onAction(action: LocationDetailAction) {
        when (action) {
            LocationDetailAction.Retry -> observeLocationDetails()
            is LocationDetailAction.SelectTab -> {
                _uiState.update { it.copy(selectedTab = action.tab) }
            }
            LocationDetailAction.OpenAddSubLocation -> {
                val parent = _uiState.value.location ?: return
                _uiState.update {
                    it.copy(editorState = AddEditLocationState.forCreate(parent))
                }
            }
            LocationDetailAction.OpenEditLocation -> {
                val current = _uiState.value.location ?: return
                _uiState.update {
                    it.copy(
                        editorState = AddEditLocationState.forEdit(
                            source = current,
                            allLocations = it.allLocations
                        )
                    )
                }
            }
            is LocationDetailAction.EditorAction -> handleEditorAction(action.action)
            LocationDetailAction.RequestDelete -> openDeleteConfirmation()
            LocationDetailAction.DismissDeleteDialog -> {
                if (_uiState.value.deleteDialog?.isDeleting == true) return
                _uiState.update { it.copy(deleteDialog = null) }
            }
            LocationDetailAction.ConfirmDelete -> confirmDelete()
            LocationDetailAction.OpenQrPreview -> openQrPreview()
            LocationDetailAction.DismissQrPreview -> dismissQrPreview()
            LocationDetailAction.SaveQrLabelPng -> saveQrLabelPng()
            is LocationDetailAction.PrintQrLabelPdf -> printQrLabelPdf(action.activity)
            LocationDetailAction.QrStoragePermissionDenied -> {
                _uiState.update { state ->
                    val qr = state.qrPreviewState ?: return@update state
                    state.copy(qrPreviewState = qr.copy(feedback = QrLabelFeedback.StoragePermissionDenied))
                }
            }
            is LocationDetailAction.UpdateItemQuantity -> updateItemQuantity(action.itemId, action.quantity)
            is LocationDetailAction.OpenMovePicker -> {
                _uiState.update { it.copy(moveTargetItem = action.itemWithDetails) }
            }
            LocationDetailAction.DismissMovePicker -> {
                _uiState.update { it.copy(moveTargetItem = null) }
            }
            LocationDetailAction.PrepareScanMove -> {
                val target = _uiState.value.moveTargetItem ?: return
                savedStateHandle[KEY_PENDING_SCAN_ITEM_ID] = target.item.id
                savedStateHandle[KEY_PENDING_SCAN_FROM_LOCATION_ID] = target.item.locationId
                _uiState.update { it.copy(moveTargetItem = null) }
            }
            is LocationDetailAction.MoveItemToLocation -> moveItem(action.location)
            is LocationDetailAction.MovePendingItemToLocationById -> movePendingScanItem(action.locationId)
            is LocationDetailAction.UndoMove -> undoMove(action.moveResult)
        }
    }

    private fun observeLocationDetails() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, hasError = false, isNotFound = false) }

            locationRepository.observeLocationById(locationId)
                .flatMapLatest { location ->
                    if (location == null) {
                        flowOf(null)
                    } else {
                        combine(
                            locationRepository.observeChildLocations(location.id),
                            itemRepository.observeItemsByPathPrefix(location.pathIds),
                            locationRepository.observeAllLocations(),
                            optimisticQuantities
                        ) { children, subtreeItems, allLocations, overrides ->
                            DetailBundle(
                                location = location,
                                children = children,
                                subtreeItems = applyQuantityOverrides(subtreeItems, overrides),
                                allLocations = allLocations
                            )
                        }
                    }
                }
                .catch { throwable ->
                    if (throwable is CancellationException) throw throwable
                    logger.e(TAG, "Failed observing location detail id=$locationId", throwable)
                    _uiState.update { it.copy(isLoading = false, hasError = true) }
                }
                .collect { bundle ->
                    if (bundle == null) {
                        _uiState.update { state ->
                            // Avoid flashing "Not found" briefly during an active cascade delete
                            // before the back-stack pop event completes.
                            if (state.deleteDialog?.isDeleting == true) {
                                state
                            } else {
                                state.copy(
                                    isLoading = false,
                                    isNotFound = true,
                                    location = null,
                                    childLocations = emptyList(),
                                    subtreeItems = emptyList()
                                )
                            }
                        }
                        return@collect
                    }

                    val directChildCounts = bundle.allLocations
                        .groupingBy { it.parentId }
                        .eachCount()

                    val childModels = bundle.children.map { child ->
                        ChildLocationRowModel(
                            location = child,
                            childLocationCount = directChildCounts[child.id] ?: 0,
                            itemCount = bundle.subtreeItems.count { itemWithDetails ->
                                LocationTreeHelper.isInsideSubtree(
                                    candidatePathIds = itemWithDetails.locationPathIds,
                                    subtreeRootPathIds = child.pathIds
                                )
                            }
                        )
                    }

                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            hasError = false,
                            isNotFound = false,
                            location = bundle.location,
                            breadcrumbs = LocationTreeHelper.parseBreadcrumbSegments(bundle.location),
                            childLocations = childModels,
                            subtreeItems = bundle.subtreeItems,
                            allLocations = bundle.allLocations,
                            todayUtcMidnightEpochMs = todayUtcMidnightProvider()
                        )
                    }
                }
        }
    }

    private fun handleEditorAction(action: AddEditLocationAction) {
        val current = _uiState.value.editorState ?: return
        when (action) {
            is AddEditLocationAction.NameChanged -> updateEditor {
                it.copy(name = action.value, nameError = null, formError = null)
            }
            is AddEditLocationAction.TypeChanged -> updateEditor {
                it.copy(locationType = action.type, formError = null)
            }
            is AddEditLocationAction.IconSelected -> updateEditor {
                it.copy(iconKey = action.iconKey)
            }
            is AddEditLocationAction.ColorSelected -> updateEditor {
                it.copy(colorHex = action.colorHex)
            }
            is AddEditLocationAction.NotesChanged -> updateEditor {
                it.copy(notes = action.value)
            }
            AddEditLocationAction.OpenParentPicker -> updateEditor {
                it.copy(isParentPickerVisible = true)
            }
            AddEditLocationAction.DismissParentPicker -> updateEditor {
                it.copy(isParentPickerVisible = false)
            }
            is AddEditLocationAction.ParentSelected -> updateEditor {
                it.copy(
                    parentId = action.parent?.id,
                    parentDisplayPath = action.parent?.fullPathName,
                    isParentPickerVisible = false,
                    formError = null
                )
            }
            is AddEditLocationAction.PhotoPicked -> handlePhotoPicked(action.uri)
            AddEditLocationAction.RemovePhoto -> {
                val removed = current.photoPath
                updateEditor { it.copy(photoPath = null, formError = null) }
                if (removed != null && pendingUnsavedPhotos.remove(removed)) {
                    viewModelScope.launch { locationMediaHelper.deletePhoto(removed) }
                }
            }
            AddEditLocationAction.Save -> saveEditor(current)
            AddEditLocationAction.Dismiss -> dismissEditor()
        }
    }

    private fun handlePhotoPicked(uri: Uri) {
        viewModelScope.launch {
            updateEditor { it.copy(isProcessingPhoto = true, formError = null) }
            when (val result = locationMediaHelper.saveLocationPhoto(uri)) {
                is AppResult.Success -> {
                    val activeEditor = _uiState.value.editorState
                    if (activeEditor == null) {
                        // Sheet was dismissed while compressing; clean up immediately so the file never leaks.
                        locationMediaHelper.deletePhoto(result.data)
                        return@launch
                    }
                    val previousPath = activeEditor.photoPath
                    pendingUnsavedPhotos.add(result.data)
                    updateEditor { it.copy(photoPath = result.data, isProcessingPhoto = false) }
                    if (previousPath != null && pendingUnsavedPhotos.remove(previousPath)) {
                        locationMediaHelper.deletePhoto(previousPath)
                    }
                }
                is AppResult.Error -> {
                    updateEditor {
                        it.copy(
                            isProcessingPhoto = false,
                            formError = LocationFormError.PHOTO_FAILED
                        )
                    }
                }
            }
        }
    }

    private fun saveEditor(state: AddEditLocationState) {
        if (state.isSaving || state.isProcessingPhoto) return
        if (state.name.trim().isBlank()) {
            updateEditor { it.copy(nameError = LocationFormError.BLANK_NAME) }
            return
        }

        viewModelScope.launch {
            updateEditor { it.copy(isSaving = true, nameError = null, formError = null) }
            val result = if (state.isEditing) {
                updateLocationUseCase(
                    UpdateLocationParams(
                        locationId = requireNotNull(state.editingLocationId),
                        name = state.name,
                        newParentId = state.parentId,
                        locationType = state.locationType,
                        iconName = state.iconKey,
                        colorHex = state.colorHex,
                        photoPath = state.photoPath,
                        notes = state.notes
                    )
                )
            } else {
                createLocationUseCase(
                    CreateLocationParams(
                        name = state.name,
                        parentId = state.parentId,
                        locationType = state.locationType,
                        iconName = state.iconKey,
                        colorHex = state.colorHex,
                        photoPath = state.photoPath,
                        notes = state.notes
                    )
                )
            }

            when (result) {
                is AppResult.Success -> {
                    state.photoPath?.let { pendingUnsavedPhotos.remove(it) }
                    cleanupPendingPhotos()
                    _uiState.update { it.copy(editorState = null) }
                    val event = if (state.isEditing) {
                        LocationDetailUiEvent.LocationUpdated(result.data.name)
                    } else {
                        LocationDetailUiEvent.LocationCreated(result.data.name)
                    }
                    _events.send(event)
                }
                is AppResult.Error -> {
                    val formError = result.throwable.toLocationFormError()
                    updateEditor {
                        it.copy(
                            isSaving = false,
                            nameError = if (result.throwable is LocationError.BlankName) formError else null,
                            formError = if (result.throwable is LocationError.BlankName) null else formError
                        )
                    }
                }
            }
        }
    }

    private fun openDeleteConfirmation() {
        _uiState.update { it.copy(deleteDialog = DeleteConfirmationState(isLoading = true)) }
        viewModelScope.launch {
            when (val summary = getLocationDeleteSummaryUseCase(locationId)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            deleteDialog = DeleteConfirmationState(
                                isLoading = false,
                                summary = summary.data
                            )
                        )
                    }
                }
                is AppResult.Error -> {
                    logger.e(TAG, "Failed to compute delete summary id=$locationId", summary.throwable)
                    _uiState.update {
                        it.copy(
                            deleteDialog = DeleteConfirmationState(
                                isLoading = false,
                                hasError = true
                            )
                        )
                    }
                }
            }
        }
    }

    private fun confirmDelete() {
        val currentDialog = _uiState.value.deleteDialog ?: return
        if (currentDialog.isDeleting) return
        val locationName = currentDialog.summary?.locationName
            ?: _uiState.value.location?.name
            ?: return

        viewModelScope.launch {
            _uiState.update {
                it.copy(deleteDialog = currentDialog.copy(isDeleting = true, hasError = false))
            }
            when (val result = deleteLocationCascadeUseCase(locationId)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(deleteDialog = null) }
                    _events.send(LocationDetailUiEvent.LocationDeletedAndExit(locationName))
                }
                is AppResult.Error -> {
                    logger.e(TAG, "Cascade delete failed id=$locationId", result.throwable)
                    _uiState.update {
                        it.copy(deleteDialog = currentDialog.copy(isDeleting = false, hasError = true))
                    }
                    _events.send(LocationDetailUiEvent.ShowDeleteError)
                }
            }
        }
    }

    private fun dismissEditor() {
        if (_uiState.value.editorState?.isSaving == true) return
        _uiState.update { it.copy(editorState = null) }
        cleanupPendingPhotos()
    }

    private fun cleanupPendingPhotos() {
        if (pendingUnsavedPhotos.isEmpty()) return
        val paths = pendingUnsavedPhotos.toList()
        pendingUnsavedPhotos.clear()
        viewModelScope.launch {
            paths.forEach { locationMediaHelper.deletePhoto(it) }
        }
    }

    private fun updateEditor(transform: (AddEditLocationState) -> AddEditLocationState) {
        _uiState.update { state ->
            val editor = state.editorState ?: return@update state
            state.copy(editorState = transform(editor))
        }
    }

    private fun openQrPreview() {
        val state = _uiState.value
        val location = state.location ?: return
        val itemsSnapshot = state.subtreeItems

        _uiState.update {
            it.copy(
                qrPreviewState = QrLabelPreviewState(
                    locationId = location.id,
                    locationName = location.name,
                    breadcrumb = location.fullPathName,
                    qrCode = location.qrCode.orEmpty(),
                    itemCount = itemsSnapshot.size,
                    isGenerating = true
                )
            )
        }

        viewModelScope.launch {
            try {
                // Backfill legacy or imported locations that predate automatic QR assignment.
                val resolvedQrCode = if (!location.qrCode.isNullOrBlank()) {
                    location.qrCode
                } else {
                    val generated = LocationTreeHelper.generateQrCode(location.id)
                    val updated = location.copy(
                        qrCode = generated,
                        updatedAt = System.currentTimeMillis()
                    )
                    locationRepository.upsertLocation(updated)
                    logger.i(TAG, "Generated missing QR code for location=${location.id}")
                    generated
                }

                val bitmap = withContext(dispatchers.default) {
                    labelExporter.renderLabelBitmap(
                        LabelRenderInput(
                            qrCode = resolvedQrCode,
                            locationName = location.name,
                            breadcrumb = location.fullPathName,
                            itemNames = itemsSnapshot.map { it.item.name },
                            totalItemCount = itemsSnapshot.size
                        )
                    )
                }

                _uiState.update { current ->
                    val preview = current.qrPreviewState
                    if (preview == null || preview.locationId != location.id) {
                        current
                    } else {
                        current.copy(
                            qrPreviewState = preview.copy(
                                qrCode = resolvedQrCode,
                                labelBitmap = bitmap,
                                isGenerating = false,
                                generateError = false
                            )
                        )
                    }
                }
            } catch (cancellation: kotlinx.coroutines.CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                logger.e(TAG, "Failed generating QR label for location=${location.id}", throwable)
                _uiState.update { current ->
                    val preview = current.qrPreviewState ?: return@update current
                    current.copy(
                        qrPreviewState = preview.copy(
                            isGenerating = false,
                            generateError = true
                        )
                    )
                }
            }
        }
    }

    private fun dismissQrPreview() {
        _uiState.update { it.copy(qrPreviewState = null) }
    }

    private fun saveQrLabelPng() {
        val preview = _uiState.value.qrPreviewState ?: return
        val bitmap = preview.labelBitmap ?: return
        if (preview.isSavingPng) return

        _uiState.update { state ->
            state.copy(qrPreviewState = preview.copy(isSavingPng = true, feedback = null))
        }

        viewModelScope.launch {
            val result = labelExporter.saveLabelPng(
                bitmap = bitmap,
                displayName = "${preview.locationName}_${preview.qrCode}"
            )
            _uiState.update { state ->
                val active = state.qrPreviewState ?: return@update state
                val feedback = when (result) {
                    is AppResult.Success -> QrLabelFeedback.Saved(result.data)
                    is AppResult.Error -> QrLabelFeedback.SaveError
                }
                state.copy(qrPreviewState = active.copy(isSavingPng = false, feedback = feedback))
            }
        }
    }

    private fun printQrLabelPdf(activity: Activity) {
        val preview = _uiState.value.qrPreviewState ?: return
        val bitmap = preview.labelBitmap ?: return
        val result = labelExporter.printLabelPdf(
            activity = activity,
            labelBitmap = bitmap,
            jobName = "Housave - ${preview.locationName}"
        )
        if (result is AppResult.Error) {
            _uiState.update { state ->
                val active = state.qrPreviewState ?: return@update state
                state.copy(qrPreviewState = active.copy(feedback = QrLabelFeedback.PrintError))
            }
        }
    }

    override fun onCleared() {
        if (pendingUnsavedPhotos.isNotEmpty()) {
            logger.d(TAG, "Detail screen cleared with ${pendingUnsavedPhotos.size} unsaved temp location photos")
        }
        super.onCleared()
    }

    private fun updateItemQuantity(itemId: String, requestedQuantity: Int) {
        val clamped = requestedQuantity.coerceAtLeast(0)
        latestRequestedQuantities[itemId] = clamped
        optimisticQuantities.update { it + (itemId to clamped) }

        val mutex = synchronized(stockMutexes) {
            stockMutexes.getOrPut(itemId) { Mutex() }
        }
        viewModelScope.launch {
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
                    _events.send(LocationDetailUiEvent.ShowItemFeedback(HomeFeedback.STOCK_ERROR))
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
            viewModelScope.launch {
                _events.send(LocationDetailUiEvent.ShowItemFeedback(HomeFeedback.MOVE_SAME_LOCATION))
            }
            return
        }

        viewModelScope.launch {
            when (val result = moveItemUseCase(itemId, targetLocationId)) {
                is AppResult.Success -> {
                    _events.send(LocationDetailUiEvent.ShowMoveSuccess(result.data))
                }
                is AppResult.Error -> {
                    val feedback = if (result.throwable is ItemError.SameLocation) {
                        HomeFeedback.MOVE_SAME_LOCATION
                    } else {
                        HomeFeedback.MOVE_ERROR
                    }
                    _events.send(LocationDetailUiEvent.ShowItemFeedback(feedback))
                }
            }
        }
    }

    private fun undoMove(moveResult: MoveItemResult) {
        viewModelScope.launch {
            when (val result = undoMoveItemUseCase(moveResult)) {
                is AppResult.Success -> {
                    _events.send(LocationDetailUiEvent.ShowUndoSuccess(moveResult.fromLocationName))
                }
                is AppResult.Error -> {
                    val feedback = if (result.throwable is ItemError.UndoUnavailable) {
                        HomeFeedback.UNDO_UNAVAILABLE
                    } else {
                        HomeFeedback.UNDO_ERROR
                    }
                    _events.send(LocationDetailUiEvent.ShowItemFeedback(feedback))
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

    private data class DetailBundle(
        val location: Location,
        val children: List<Location>,
        val subtreeItems: List<ItemWithDetails>,
        val allLocations: List<Location>
    )

    private companion object {
        const val KEY_PENDING_SCAN_ITEM_ID = "pending_scan_move_item_id"
        const val KEY_PENDING_SCAN_FROM_LOCATION_ID = "pending_scan_move_from_location_id"
        const val TAG = "[LocationDetail]"
    }
}
