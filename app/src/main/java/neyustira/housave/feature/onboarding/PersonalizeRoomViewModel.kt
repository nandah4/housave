package neyustira.housave.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.DefaultRoomPresets
import neyustira.housave.domain.model.RoomPreset
import neyustira.housave.domain.usecase.CompleteOnboardingUseCase
import javax.inject.Inject

data class PersonalizeUiState(
    val presets: List<RoomPreset> = DefaultRoomPresets.ALL,
    val selectedKeys: Set<String> = DefaultRoomPresets.ALL
        .filter { it.defaultSelected }
        .map { it.key }
        .toSet(),
    val isSaving: Boolean = false,
    val hasError: Boolean = false
)

sealed interface PersonalizeAction {
    data class TogglePreset(val key: String) : PersonalizeAction
    data object FinishSetup : PersonalizeAction
    data object SkipForNow : PersonalizeAction
    data object DismissError : PersonalizeAction
}

sealed interface PersonalizeUiEvent {
    data object OnboardingCompleted : PersonalizeUiEvent
    data object ShowSaveError : PersonalizeUiEvent
}

@HiltViewModel
class PersonalizeRoomViewModel @Inject constructor(
    private val completeOnboardingUseCase: CompleteOnboardingUseCase,
    private val logger: AppLogger
) : ViewModel() {

    private val _uiState = MutableStateFlow(PersonalizeUiState())
    val uiState: StateFlow<PersonalizeUiState> = _uiState.asStateFlow()

    private val _events = Channel<PersonalizeUiEvent>(Channel.BUFFERED)
    val events: Flow<PersonalizeUiEvent> = _events.receiveAsFlow()

    fun onAction(action: PersonalizeAction) {
        when (action) {
            is PersonalizeAction.TogglePreset -> togglePreset(action.key)
            PersonalizeAction.FinishSetup -> completeOnboarding(useSelected = true)
            PersonalizeAction.SkipForNow -> completeOnboarding(useSelected = false)
            PersonalizeAction.DismissError -> _uiState.update { it.copy(hasError = false) }
        }
    }

    private fun togglePreset(key: String) {
        _uiState.update { state ->
            val updated = if (key in state.selectedKeys) {
                state.selectedKeys - key
            } else {
                state.selectedKeys + key
            }
            state.copy(selectedKeys = updated, hasError = false)
        }
    }

    private fun completeOnboarding(useSelected: Boolean) {
        val currentState = _uiState.value
        if (currentState.isSaving) return

        val presetsToCreate = if (useSelected) {
            currentState.presets.filter { it.key in currentState.selectedKeys }
        } else {
            emptyList()
        }

        if (useSelected && presetsToCreate.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, hasError = false) }
            when (val result = completeOnboardingUseCase(presetsToCreate)) {
                is AppResult.Success -> {
                    logger.i(TAG, "Onboarding completed with roomsCreated=${result.data}")
                    _uiState.update { it.copy(isSaving = false) }
                    _events.send(PersonalizeUiEvent.OnboardingCompleted)
                }

                is AppResult.Error -> {
                    logger.e(TAG, "Failed to complete onboarding", result.throwable)
                    _uiState.update { it.copy(isSaving = false, hasError = true) }
                    _events.send(PersonalizeUiEvent.ShowSaveError)
                }
            }
        }
    }

    private companion object {
        const val TAG = "[PersonalizeRooms]"
    }
}
