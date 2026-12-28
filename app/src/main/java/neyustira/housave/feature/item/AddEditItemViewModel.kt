package neyustira.housave.feature.item

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.core.media.CameraCaptureTarget
import neyustira.housave.core.media.ItemMediaHelper
import neyustira.housave.domain.model.Category
import neyustira.housave.domain.model.ItemError
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.PhotoType
import neyustira.housave.domain.repository.CategoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.usecase.SaveItemParams
import neyustira.housave.domain.usecase.SaveItemPhotoInput
import neyustira.housave.domain.usecase.SaveItemUseCase
import neyustira.housave.navigation.AddEditItemRoute
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class DraftItemPhoto(
    val draftId: String = UUID.randomUUID().toString(),
    val existingId: String? = null,
    val filePath: String,
    val photoType: PhotoType = PhotoType.ITEM,
    val isPrimary: Boolean = false
)

enum class ItemDatePickerTarget {
    PURCHASE,
    EXPIRY
}

enum class ItemFormError {
    BLANK_NAME,
    LOCATION_REQUIRED,
    INVALID_QUANTITY,
    PHOTO_FAILED,
    SAVE_FAILED
}

data class AddEditItemUiState(
    val isLoading: Boolean = true,
    val isEditing: Boolean = false,
    val isNotFound: Boolean = false,
    val hasLoadError: Boolean = false,
    val photos: List<DraftItemPhoto> = emptyList(),
    val isProcessingPhoto: Boolean = false,
    val photoError: Boolean = false,
    val isPhotoSourceSheetVisible: Boolean = false,
    val pendingPhotoType: PhotoType = PhotoType.ITEM,
    val name: String = "",
    val nameError: ItemFormError? = null,
    val selectedLocation: Location? = null,
    val locationError: ItemFormError? = null,
    val isLocationPickerVisible: Boolean = false,
    val isAdditionalExpanded: Boolean = false,
    val isConsumable: Boolean = false,
    val quantity: Int = 1,
    val minQuantityText: String = "",
    val minQuantityError: ItemFormError? = null,
    val unit: String = "",
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: String? = null,
    val purchaseDate: Long? = null,
    val expiryDate: Long? = null,
    val activeDatePicker: ItemDatePickerTarget? = null,
    val notes: String = "",
    val externalBarcode: String? = null,
    val isSaving: Boolean = false,
    val formError: ItemFormError? = null
)

sealed interface AddEditItemAction {
    data object RetryLoad : AddEditItemAction
    data object OpenPhotoSourceSheet : AddEditItemAction
    data object DismissPhotoSourceSheet : AddEditItemAction
    data class SelectPendingPhotoType(val photoType: PhotoType) : AddEditItemAction
    data class PhotoPicked(val uri: Uri, val photoType: PhotoType) : AddEditItemAction
    data class CameraPhotoCaptured(val filePath: String, val photoType: PhotoType) : AddEditItemAction
    data class CameraPhotoCancelled(val filePath: String?) : AddEditItemAction
    data class TogglePhotoType(val draftId: String) : AddEditItemAction
    data class SetPrimaryPhoto(val draftId: String) : AddEditItemAction
    data class RemovePhoto(val draftId: String) : AddEditItemAction
    data class NameChanged(val value: String) : AddEditItemAction
    data object OpenLocationPicker : AddEditItemAction
    data object DismissLocationPicker : AddEditItemAction
    data class LocationSelected(val location: Location) : AddEditItemAction
    data class LocationSelectedById(val locationId: String) : AddEditItemAction
    data object ToggleAdditionalExpanded : AddEditItemAction
    data class ConsumableChanged(val isConsumable: Boolean) : AddEditItemAction
    data class QuantityChanged(val quantity: Int) : AddEditItemAction
    data class MinQuantityChanged(val value: String) : AddEditItemAction
    data class UnitChanged(val value: String) : AddEditItemAction
    data class CategoryToggled(val categoryId: String) : AddEditItemAction
    data class OpenDatePicker(val target: ItemDatePickerTarget) : AddEditItemAction
    data object DismissDatePicker : AddEditItemAction
    data class DateSelected(val target: ItemDatePickerTarget, val epochMs: Long?) : AddEditItemAction
    data class ClearDate(val target: ItemDatePickerTarget) : AddEditItemAction
    data class NotesChanged(val value: String) : AddEditItemAction
    data object Save : AddEditItemAction
    data object Exit : AddEditItemAction
}

sealed interface AddEditItemUiEvent {
    data class ItemSaved(val itemId: String, val itemName: String, val isEditing: Boolean) : AddEditItemUiEvent
    data object NavigateBack : AddEditItemUiEvent
}

@HiltViewModel
class AddEditItemViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val itemRepository: ItemRepository,
    private val locationRepository: LocationRepository,
    private val categoryRepository: CategoryRepository,
    private val saveItemUseCase: SaveItemUseCase,
    private val itemMediaHelper: ItemMediaHelper,
    private val dispatchers: DispatcherProvider,
    private val logger: AppLogger
) : ViewModel() {

    private val route: AddEditItemRoute = savedStateHandle.toRoute()
    private val editingItemId: String? = route.itemId?.takeIf { it.isNotBlank() }

    private val _uiState = MutableStateFlow(
        AddEditItemUiState(
            isLoading = true,
            isEditing = editingItemId != null,
            externalBarcode = route.prefilledBarcode?.takeIf { it.isNotBlank() }
        )
    )
    val uiState: StateFlow<AddEditItemUiState> = _uiState.asStateFlow()

    private val _events = Channel<AddEditItemUiEvent>(Channel.BUFFERED)
    val events: Flow<AddEditItemUiEvent> = _events.receiveAsFlow()

    private val pendingUnsavedPhotos = mutableSetOf<String>()
    private var isExiting = false
    private var isSaved = false

    init {
        observeCategories()
        loadInitialData()
    }

    fun resolvePhotoFile(relativePath: String?): File? = itemMediaHelper.resolveFile(relativePath)

    fun createCameraCaptureTarget(): CameraCaptureTarget = itemMediaHelper.createCameraCaptureTarget()

    fun onAction(action: AddEditItemAction) {
        when (action) {
            AddEditItemAction.RetryLoad -> loadInitialData()
            AddEditItemAction.OpenPhotoSourceSheet -> _uiState.update {
                it.copy(isPhotoSourceSheetVisible = true, photoError = false)
            }
            AddEditItemAction.DismissPhotoSourceSheet -> _uiState.update {
                it.copy(isPhotoSourceSheetVisible = false)
            }
            is AddEditItemAction.SelectPendingPhotoType -> _uiState.update {
                it.copy(pendingPhotoType = action.photoType)
            }
            is AddEditItemAction.PhotoPicked -> handleGalleryPhoto(action.uri, action.photoType)
            is AddEditItemAction.CameraPhotoCaptured -> handleCameraPhoto(action.filePath, action.photoType)
            is AddEditItemAction.CameraPhotoCancelled -> {
                action.filePath?.let { path ->
                    viewModelScope.launch {
                        withContext(NonCancellable + dispatchers.io) {
                            itemMediaHelper.deleteTempFile(File(path))
                        }
                    }
                }
            }
            is AddEditItemAction.TogglePhotoType -> togglePhotoType(action.draftId)
            is AddEditItemAction.SetPrimaryPhoto -> setPrimaryPhoto(action.draftId)
            is AddEditItemAction.RemovePhoto -> removePhoto(action.draftId)
            is AddEditItemAction.NameChanged -> _uiState.update {
                it.copy(name = action.value, nameError = null, formError = null)
            }
            AddEditItemAction.OpenLocationPicker -> _uiState.update {
                it.copy(isLocationPickerVisible = true)
            }
            AddEditItemAction.DismissLocationPicker -> _uiState.update {
                it.copy(isLocationPickerVisible = false)
            }
            is AddEditItemAction.LocationSelected -> _uiState.update {
                it.copy(
                    selectedLocation = action.location,
                    locationError = null,
                    isLocationPickerVisible = false,
                    formError = null
                )
            }
            is AddEditItemAction.LocationSelectedById -> selectLocationById(action.locationId)
            AddEditItemAction.ToggleAdditionalExpanded -> _uiState.update {
                it.copy(isAdditionalExpanded = !it.isAdditionalExpanded)
            }
            is AddEditItemAction.ConsumableChanged -> _uiState.update {
                it.copy(
                    isConsumable = action.isConsumable,
                    minQuantityError = null,
                    formError = null
                )
            }
            is AddEditItemAction.QuantityChanged -> _uiState.update {
                it.copy(quantity = action.quantity.coerceAtLeast(0), formError = null)
            }
            is AddEditItemAction.MinQuantityChanged -> {
                val filtered = action.value.filter { ch -> ch.isDigit() }
                _uiState.update {
                    it.copy(minQuantityText = filtered, minQuantityError = null, formError = null)
                }
            }
            is AddEditItemAction.UnitChanged -> _uiState.update {
                it.copy(unit = action.value)
            }
            is AddEditItemAction.CategoryToggled -> _uiState.update {
                val nextCategory = if (it.selectedCategoryId == action.categoryId) null else action.categoryId
                it.copy(selectedCategoryId = nextCategory)
            }
            is AddEditItemAction.OpenDatePicker -> _uiState.update {
                it.copy(activeDatePicker = action.target)
            }
            AddEditItemAction.DismissDatePicker -> _uiState.update {
                it.copy(activeDatePicker = null)
            }
            is AddEditItemAction.DateSelected -> _uiState.update {
                when (action.target) {
                    ItemDatePickerTarget.PURCHASE -> it.copy(purchaseDate = action.epochMs, activeDatePicker = null)
                    ItemDatePickerTarget.EXPIRY -> it.copy(expiryDate = action.epochMs, activeDatePicker = null)
                }
            }
            is AddEditItemAction.ClearDate -> _uiState.update {
                when (action.target) {
                    ItemDatePickerTarget.PURCHASE -> it.copy(purchaseDate = null)
                    ItemDatePickerTarget.EXPIRY -> it.copy(expiryDate = null)
                }
            }
            is AddEditItemAction.NotesChanged -> _uiState.update {
                it.copy(notes = action.value)
            }
            AddEditItemAction.Save -> saveItem()
            AddEditItemAction.Exit -> exitAndCleanup()
        }
    }

    private fun observeCategories() {
        viewModelScope.launch {
            categoryRepository.observeAllCategories()
                .catch { throwable ->
                    logger.w(TAG, "Failed observing categories for item form", throwable)
                }
                .collect { categories ->
                    _uiState.update { it.copy(categories = categories) }
                }
        }
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isNotFound = false, hasLoadError = false) }
            try {
                if (editingItemId != null) {
                    val item = itemRepository.getItemById(editingItemId)
                    if (item == null) {
                        _uiState.update { it.copy(isLoading = false, isNotFound = true) }
                        return@launch
                    }
                    val location = locationRepository.getLocationById(item.locationId)
                    val photos = itemRepository.getPhotosForItem(item.id).map { photo ->
                        DraftItemPhoto(
                            draftId = photo.id,
                            existingId = photo.id,
                            filePath = photo.filePath,
                            photoType = photo.photoType,
                            isPrimary = photo.isPrimary
                        )
                    }
                    val hasOptionalFields = item.isConsumable ||
                        item.quantity != 1 ||
                        item.minQuantity != null ||
                        !item.unit.isNullOrBlank() ||
                        item.categoryId != null ||
                        item.purchaseDate != null ||
                        item.expiryDate != null ||
                        !item.description.isNullOrBlank()

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isEditing = true,
                            photos = photos,
                            name = item.name,
                            selectedLocation = location,
                            isAdditionalExpanded = hasOptionalFields,
                            isConsumable = item.isConsumable,
                            quantity = item.quantity,
                            minQuantityText = item.minQuantity?.toString().orEmpty(),
                            unit = item.unit.orEmpty(),
                            selectedCategoryId = item.categoryId,
                            purchaseDate = item.purchaseDate,
                            expiryDate = item.expiryDate,
                            notes = item.description.orEmpty(),
                            externalBarcode = item.externalBarcode
                        )
                    }
                } else {
                    val prefilledLocation = route.prefilledLocationId
                        ?.takeIf { it.isNotBlank() }
                        ?.let { locationRepository.getLocationById(it) }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isEditing = false,
                            selectedLocation = prefilledLocation,
                            isAdditionalExpanded = false
                        )
                    }
                }
            } catch (cancellation: kotlinx.coroutines.CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                logger.e(TAG, "Failed loading item form item=$editingItemId", throwable)
                _uiState.update { it.copy(isLoading = false, hasLoadError = true) }
            }
        }
    }

    private fun handleGalleryPhoto(uri: Uri, photoType: PhotoType) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingPhoto = true, photoError = false) }
            // Keep compression + exit cleanup indivisible so cancellation cannot orphan a saved WebP.
            withContext(NonCancellable) {
                when (val result = itemMediaHelper.saveItemPhoto(uri)) {
                    is AppResult.Success -> onCompressedPhotoReady(result.data, photoType)
                    is AppResult.Error -> _uiState.update {
                        it.copy(isProcessingPhoto = false, photoError = true)
                    }
                }
            }
        }
    }

    private fun handleCameraPhoto(filePath: String, photoType: PhotoType) {
        val tempFile = File(filePath)
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingPhoto = true, photoError = false) }
            withContext(NonCancellable) {
                try {
                    when (val result = itemMediaHelper.saveItemPhotoFromFile(tempFile)) {
                        is AppResult.Success -> onCompressedPhotoReady(result.data, photoType)
                        is AppResult.Error -> _uiState.update {
                            it.copy(isProcessingPhoto = false, photoError = true)
                        }
                    }
                } finally {
                    withContext(dispatchers.io) {
                        itemMediaHelper.deleteTempFile(tempFile)
                    }
                }
            }
        }
    }

    private suspend fun onCompressedPhotoReady(relativePath: String, photoType: PhotoType) {
        if (isExiting) {
            // Form closed while compressing; remove immediately so no orphan WebP stays on disk.
            withContext(NonCancellable + dispatchers.io) {
                itemMediaHelper.deletePhoto(relativePath)
            }
            return
        }
        pendingUnsavedPhotos.add(relativePath)
        _uiState.update { state ->
            val newPhoto = DraftItemPhoto(
                filePath = relativePath,
                photoType = photoType,
                isPrimary = state.photos.isEmpty()
            )
            state.copy(
                photos = state.photos + newPhoto,
                isProcessingPhoto = false,
                photoError = false
            )
        }
    }

    private fun togglePhotoType(draftId: String) {
        _uiState.update { state ->
            state.copy(
                photos = state.photos.map { photo ->
                    if (photo.draftId == draftId) {
                        val nextType = if (photo.photoType == PhotoType.ITEM) PhotoType.CONTEXT else PhotoType.ITEM
                        photo.copy(photoType = nextType)
                    } else {
                        photo
                    }
                }
            )
        }
    }

    private fun setPrimaryPhoto(draftId: String) {
        _uiState.update { state ->
            state.copy(
                photos = state.photos.map { photo ->
                    photo.copy(isPrimary = photo.draftId == draftId)
                }
            )
        }
    }

    private fun removePhoto(draftId: String) {
        val current = _uiState.value
        val target = current.photos.firstOrNull { it.draftId == draftId } ?: return
        val remaining = current.photos.filterNot { it.draftId == draftId }
        val normalizedRemaining = if (target.isPrimary && remaining.isNotEmpty()) {
            remaining.mapIndexed { index, photo -> photo.copy(isPrimary = index == 0) }
        } else {
            remaining
        }

        _uiState.update { it.copy(photos = normalizedRemaining) }

        // Only delete newly added unsaved temp files immediately; persisted photos are removed
        // strictly after the SaveItemUseCase database transaction commits.
        if (pendingUnsavedPhotos.remove(target.filePath)) {
            viewModelScope.launch {
                itemMediaHelper.deletePhoto(target.filePath)
            }
        }
    }

    private fun selectLocationById(locationId: String) {
        viewModelScope.launch {
            val location = locationRepository.getLocationById(locationId) ?: return@launch
            _uiState.update {
                it.copy(
                    selectedLocation = location,
                    locationError = null,
                    isLocationPickerVisible = false,
                    formError = null
                )
            }
        }
    }

    private fun saveItem() {
        val state = _uiState.value
        if (state.isSaving || isSaved || state.isProcessingPhoto || state.isLoading || state.isNotFound) return

        val nameError = if (state.name.trim().isBlank()) ItemFormError.BLANK_NAME else null
        val locationError = if (state.selectedLocation == null) ItemFormError.LOCATION_REQUIRED else null

        val parsedMinQty: Int? = if (state.isConsumable && state.minQuantityText.isNotBlank()) {
            state.minQuantityText.toIntOrNull()
        } else {
            null
        }
        val minQtyError = if (state.isConsumable && state.minQuantityText.isNotBlank() && (parsedMinQty == null || parsedMinQty < 0)) {
            ItemFormError.INVALID_QUANTITY
        } else {
            null
        }

        if (nameError != null || locationError != null || minQtyError != null) {
            _uiState.update {
                it.copy(
                    nameError = nameError,
                    locationError = locationError,
                    minQuantityError = minQtyError,
                    isAdditionalExpanded = if (minQtyError != null) true else it.isAdditionalExpanded
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSaving = true, nameError = null, locationError = null, minQuantityError = null, formError = null)
            }
            val result = saveItemUseCase(
                SaveItemParams(
                    itemId = editingItemId,
                    name = state.name,
                    locationId = state.selectedLocation?.id,
                    categoryId = state.selectedCategoryId,
                    description = state.notes,
                    quantity = state.quantity,
                    minQuantity = parsedMinQty,
                    unit = state.unit,
                    isConsumable = state.isConsumable,
                    purchaseDate = state.purchaseDate,
                    expiryDate = state.expiryDate,
                    externalBarcode = state.externalBarcode,
                    photos = state.photos.map { draft ->
                        SaveItemPhotoInput(
                            id = draft.existingId,
                            filePath = draft.filePath,
                            photoType = draft.photoType,
                            isPrimary = draft.isPrimary
                        )
                    }
                )
            )
            when (result) {
                is AppResult.Success -> {
                    isSaved = true
                    val savedPaths = state.photos.map { it.filePath }.toSet()
                    pendingUnsavedPhotos.removeAll(savedPaths)
                    cleanupPendingUnsavedPhotos()
                    _uiState.update { it.copy(isSaving = false) }
                    _events.send(
                        AddEditItemUiEvent.ItemSaved(
                            itemId = result.data.id,
                            itemName = result.data.name,
                            isEditing = state.isEditing
                        )
                    )
                }
                is AppResult.Error -> {
                    val error = when (result.throwable) {
                        ItemError.BlankName -> ItemFormError.BLANK_NAME
                        ItemError.LocationRequired, ItemError.LocationNotFound -> ItemFormError.LOCATION_REQUIRED
                        ItemError.InvalidQuantity -> ItemFormError.INVALID_QUANTITY
                        else -> ItemFormError.SAVE_FAILED
                    }
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            nameError = if (error == ItemFormError.BLANK_NAME) error else null,
                            locationError = if (error == ItemFormError.LOCATION_REQUIRED) error else null,
                            minQuantityError = if (error == ItemFormError.INVALID_QUANTITY) error else null,
                            formError = if (error == ItemFormError.SAVE_FAILED) error else null
                        )
                    }
                }
            }
        }
    }

    private fun exitAndCleanup() {
        if (_uiState.value.isSaving || isExiting) return
        isExiting = true
        viewModelScope.launch {
            if (!isSaved) {
                cleanupPendingUnsavedPhotos()
            }
            _events.send(AddEditItemUiEvent.NavigateBack)
        }
    }

    private suspend fun cleanupPendingUnsavedPhotos() {
        if (pendingUnsavedPhotos.isEmpty()) return
        val toDelete = pendingUnsavedPhotos.toList()
        pendingUnsavedPhotos.clear()
        withContext(NonCancellable + dispatchers.io) {
            itemMediaHelper.deletePhotos(toDelete)
        }
    }

    private companion object {
        const val TAG = "[AddEditItem]"
    }
}
