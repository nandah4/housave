package neyustira.housave.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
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
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.designsystem.component.LocationIconMapper
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Category
import neyustira.housave.domain.model.CategoryError
import neyustira.housave.domain.repository.CategoryRepository
import neyustira.housave.domain.usecase.DeleteCategoryUseCase
import neyustira.housave.domain.usecase.SaveCategoryRequest
import neyustira.housave.domain.usecase.SaveCategoryUseCase
import javax.inject.Inject

data class CategoryListItem(
    val category: Category,
    val itemCount: Int
)

enum class CategoryFormError {
    BLANK_NAME,
    DUPLICATE_NAME,
    GENERIC
}

data class CategoryEditorState(
    val editingCategoryId: String? = null,
    val name: String = "",
    val iconName: String = Category.DEFAULT_ICON,
    val colorHex: String = LocationIconMapper.DEFAULT_COLOR_HEX,
    val isSaving: Boolean = false,
    val error: CategoryFormError? = null
)

data class CategoryManagerUiState(
    val isLoading: Boolean = true,
    val loadError: Boolean = false,
    val categories: List<CategoryListItem> = emptyList(),
    val editorState: CategoryEditorState? = null,
    val pendingDeleteCategory: Category? = null,
    val isDeleting: Boolean = false
)

sealed interface CategoryManagerAction {
    data object RetryLoad : CategoryManagerAction
    data object OpenAddSheet : CategoryManagerAction
    data class OpenEditSheet(val category: Category) : CategoryManagerAction
    data object DismissSheet : CategoryManagerAction
    data class UpdateName(val value: String) : CategoryManagerAction
    data class SelectIcon(val iconKey: String) : CategoryManagerAction
    data class SelectColor(val colorHex: String) : CategoryManagerAction
    data object SaveCategory : CategoryManagerAction
    data class RequestDelete(val category: Category) : CategoryManagerAction
    data object DismissDeleteDialog : CategoryManagerAction
    data object ConfirmDelete : CategoryManagerAction
}

sealed interface CategoryManagerUiEvent {
    data class CategoryCreated(val name: String) : CategoryManagerUiEvent
    data class CategoryUpdated(val name: String) : CategoryManagerUiEvent
    data class CategoryDeleted(val name: String) : CategoryManagerUiEvent
    data object DefaultCategoryProtected : CategoryManagerUiEvent
    data object GenericError : CategoryManagerUiEvent
}

@HiltViewModel
class CategoryManagerViewModel @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val saveCategoryUseCase: SaveCategoryUseCase,
    private val deleteCategoryUseCase: DeleteCategoryUseCase,
    private val logger: AppLogger
) : ViewModel() {

    private val _uiState = MutableStateFlow(CategoryManagerUiState())
    val uiState: StateFlow<CategoryManagerUiState> = _uiState.asStateFlow()

    private val _events = Channel<CategoryManagerUiEvent>(Channel.BUFFERED)
    val events: Flow<CategoryManagerUiEvent> = _events.receiveAsFlow()

    private var observeJob: Job? = null

    init {
        observeCategories()
    }

    fun onAction(action: CategoryManagerAction) {
        when (action) {
            CategoryManagerAction.RetryLoad -> observeCategories()
            CategoryManagerAction.OpenAddSheet -> {
                _uiState.update {
                    it.copy(
                        editorState = CategoryEditorState(
                            editingCategoryId = null,
                            name = "",
                            iconName = Category.DEFAULT_ICON,
                            colorHex = LocationIconMapper.DEFAULT_COLOR_HEX
                        )
                    )
                }
            }
            is CategoryManagerAction.OpenEditSheet -> {
                val category = action.category
                _uiState.update {
                    it.copy(
                        editorState = CategoryEditorState(
                            editingCategoryId = category.id,
                            name = category.name,
                            iconName = category.iconName,
                            colorHex = category.colorHex
                        )
                    )
                }
            }
            CategoryManagerAction.DismissSheet -> {
                if (_uiState.value.editorState?.isSaving != true) {
                    _uiState.update { it.copy(editorState = null) }
                }
            }
            is CategoryManagerAction.UpdateName -> {
                _uiState.update { state ->
                    state.copy(
                        editorState = state.editorState?.copy(
                            name = action.value,
                            error = null
                        )
                    )
                }
            }
            is CategoryManagerAction.SelectIcon -> {
                _uiState.update { state ->
                    state.copy(editorState = state.editorState?.copy(iconName = action.iconKey))
                }
            }
            is CategoryManagerAction.SelectColor -> {
                _uiState.update { state ->
                    state.copy(editorState = state.editorState?.copy(colorHex = action.colorHex))
                }
            }
            CategoryManagerAction.SaveCategory -> saveCategory()
            is CategoryManagerAction.RequestDelete -> {
                if (action.category.isDefault) {
                    _events.trySend(CategoryManagerUiEvent.DefaultCategoryProtected)
                } else {
                    _uiState.update { it.copy(pendingDeleteCategory = action.category) }
                }
            }
            CategoryManagerAction.DismissDeleteDialog -> {
                if (!_uiState.value.isDeleting) {
                    _uiState.update { it.copy(pendingDeleteCategory = null) }
                }
            }
            CategoryManagerAction.ConfirmDelete -> confirmDelete()
        }
    }

    private fun observeCategories() {
        observeJob?.cancel()
        _uiState.update { it.copy(isLoading = true, loadError = false) }
        observeJob = viewModelScope.launch {
            combine(
                categoryRepository.observeAllCategories(),
                categoryRepository.observeItemCountsByCategory()
            ) { categories, itemCounts ->
                categories.map { category ->
                    CategoryListItem(
                        category = category,
                        itemCount = itemCounts[category.id] ?: 0
                    )
                }
            }
                .catch { throwable ->
                    if (throwable is CancellationException) throw throwable
                    logger.e(TAG, "Failed observing categories", throwable)
                    _uiState.update { it.copy(isLoading = false, loadError = true) }
                }
                .collect { items ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadError = false,
                            categories = items
                        )
                    }
                }
        }
    }

    private fun saveCategory() {
        val editor = _uiState.value.editorState ?: return
        if (editor.isSaving) return

        _uiState.update { state ->
            state.copy(editorState = editor.copy(isSaving = true, error = null))
        }

        viewModelScope.launch {
            val result = saveCategoryUseCase(
                SaveCategoryRequest(
                    editingCategoryId = editor.editingCategoryId,
                    name = editor.name,
                    iconName = editor.iconName,
                    colorHex = editor.colorHex
                )
            )
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(editorState = null) }
                    val event = if (editor.editingCategoryId != null) {
                        CategoryManagerUiEvent.CategoryUpdated(result.data.name)
                    } else {
                        CategoryManagerUiEvent.CategoryCreated(result.data.name)
                    }
                    _events.send(event)
                }
                is AppResult.Error -> {
                    val formError = when (result.throwable) {
                        is CategoryError.BlankName -> CategoryFormError.BLANK_NAME
                        is CategoryError.DuplicateName -> CategoryFormError.DUPLICATE_NAME
                        else -> CategoryFormError.GENERIC
                    }
                    _uiState.update { state ->
                        state.copy(
                            editorState = state.editorState?.copy(
                                isSaving = false,
                                error = formError
                            )
                        )
                    }
                }
            }
        }
    }

    private fun confirmDelete() {
        val target = _uiState.value.pendingDeleteCategory ?: return
        if (_uiState.value.isDeleting) return

        _uiState.update { it.copy(isDeleting = true) }
        viewModelScope.launch {
            when (val result = deleteCategoryUseCase(target.id)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(isDeleting = false, pendingDeleteCategory = null)
                    }
                    _events.send(CategoryManagerUiEvent.CategoryDeleted(target.name))
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(isDeleting = false, pendingDeleteCategory = null)
                    }
                    val event = if (result.throwable is CategoryError.DefaultCategoryProtected) {
                        CategoryManagerUiEvent.DefaultCategoryProtected
                    } else {
                        CategoryManagerUiEvent.GenericError
                    }
                    _events.send(event)
                }
            }
        }
    }

    private companion object {
        const val TAG = "[CategoryManager]"
    }
}
