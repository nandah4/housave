package neyustira.housave.feature.location.component

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.core.media.LocationMediaHelper
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationError
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.usecase.CreateLocationParams
import neyustira.housave.domain.usecase.CreateLocationUseCase
import java.io.File
import javax.inject.Inject

data class LocationPickerUiState(
    val allLocations: List<Location> = emptyList(),
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val editorState: AddEditLocationState? = null
)

sealed interface LocationPickerAction {
    data object Retry : LocationPickerAction
    data class OpenCreateLocation(val parent: Location?) : LocationPickerAction
    data class EditorAction(val action: AddEditLocationAction) : LocationPickerAction
}

sealed interface LocationPickerUiEvent {
    data class LocationCreatedAndSelected(val location: Location) : LocationPickerUiEvent
}

@HiltViewModel
class LocationPickerViewModel @Inject constructor(
    private val locationRepository: LocationRepository,
    private val createLocationUseCase: CreateLocationUseCase,
    private val locationMediaHelper: LocationMediaHelper,
    private val logger: AppLogger
) : ViewModel() {

    private val _uiState = MutableStateFlow(LocationPickerUiState())
    val uiState: StateFlow<LocationPickerUiState> = _uiState.asStateFlow()

    private val _events = Channel<LocationPickerUiEvent>(Channel.BUFFERED)
    val events: Flow<LocationPickerUiEvent> = _events.receiveAsFlow()

    private var observingJob: kotlinx.coroutines.Job? = null
    private val pendingUnsavedPhotos = mutableSetOf<String>()

    init {
        observeLocations()
    }

    fun resolvePhotoFile(relativePath: String?): File? = locationMediaHelper.resolveFile(relativePath)

    fun onAction(action: LocationPickerAction) {
        when (action) {
            LocationPickerAction.Retry -> observeLocations()
            is LocationPickerAction.OpenCreateLocation -> {
                _uiState.update { it.copy(editorState = AddEditLocationState.forCreate(action.parent)) }
            }
            is LocationPickerAction.EditorAction -> handleEditorAction(action.action)
        }
    }

    private fun observeLocations() {
        observingJob?.cancel()
        observingJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, hasError = false) }
            locationRepository.observeAllLocations()
                .catch { throwable ->
                    logger.e(TAG, "Failed observing locations for picker", throwable)
                    _uiState.update { it.copy(isLoading = false, hasError = true) }
                }
                .collect { locations ->
                    _uiState.update {
                        it.copy(
                            allLocations = locations,
                            isLoading = false,
                            hasError = false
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
            is AddEditLocationAction.TypeChanged -> updateEditor { state ->
                state.copy(locationType = action.type, formError = null)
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
            AddEditLocationAction.Save -> saveNewLocation(current)
            AddEditLocationAction.Dismiss -> dismissEditorAndCleanup()
        }
    }

    private fun handlePhotoPicked(uri: android.net.Uri) {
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

    private fun saveNewLocation(state: AddEditLocationState) {
        if (state.isSaving || state.isProcessingPhoto) return
        if (state.name.trim().isBlank()) {
            updateEditor { it.copy(nameError = LocationFormError.BLANK_NAME) }
            return
        }

        viewModelScope.launch {
            updateEditor { it.copy(isSaving = true, nameError = null, formError = null) }
            val result = createLocationUseCase(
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
            when (result) {
                is AppResult.Success -> {
                    state.photoPath?.let { pendingUnsavedPhotos.remove(it) }
                    cleanupPendingPhotos()
                    _uiState.update { it.copy(editorState = null) }
                    _events.send(LocationPickerUiEvent.LocationCreatedAndSelected(result.data))
                }
                is AppResult.Error -> {
                    val error = result.throwable.toLocationFormError()
                    updateEditor {
                        it.copy(
                            isSaving = false,
                            nameError = if (result.throwable is LocationError.BlankName) error else null,
                            formError = if (result.throwable is LocationError.BlankName) null else error
                        )
                    }
                }
            }
        }
    }

    private fun dismissEditorAndCleanup() {
        if (_uiState.value.editorState?.isSaving == true) return
        _uiState.update { it.copy(editorState = null) }
        cleanupPendingPhotos()
    }

    private fun cleanupPendingPhotos() {
        if (pendingUnsavedPhotos.isEmpty()) return
        val toDelete = pendingUnsavedPhotos.toList()
        pendingUnsavedPhotos.clear()
        viewModelScope.launch {
            toDelete.forEach { locationMediaHelper.deletePhoto(it) }
        }
    }

    private fun updateEditor(transform: (AddEditLocationState) -> AddEditLocationState) {
        _uiState.update { state ->
            val editor = state.editorState ?: return@update state
            state.copy(editorState = transform(editor))
        }
    }

    override fun onCleared() {
        if (pendingUnsavedPhotos.isNotEmpty()) {
            // Best-effort notice only; ViewModel scope is closing so orphaned files
            // never block exit and stay harmless until cleanup.
            logger.d(TAG, "Picker cleared with ${pendingUnsavedPhotos.size} unsaved temp location photos")
        }
        super.onCleared()
    }

    private companion object {
        const val TAG = "[LocationPicker]"
    }
}
