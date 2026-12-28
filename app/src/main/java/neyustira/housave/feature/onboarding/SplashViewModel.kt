package neyustira.housave.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.data.backup.PostRestoreInitializer
import neyustira.housave.domain.repository.PreferencesRepository
import javax.inject.Inject

enum class SplashDestination {
    HOME,
    ONBOARDING
}

data class SplashUiState(
    val isChecking: Boolean = true,
    val destination: SplashDestination? = null
)

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val postRestoreInitializer: PostRestoreInitializer,
    private val logger: AppLogger
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        resolveStartDestination()
    }

    private fun resolveStartDestination() {
        viewModelScope.launch {
            try {
                postRestoreInitializer.runIfPending()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                logger.e(TAG, "Post-restore initialization failed", exception)
            }
            val completed = try {
                preferencesRepository.preferencesFlow.first().isOnboardingCompleted
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                logger.w(TAG, "Failed reading onboarding flag; routing to onboarding", exception)
                false
            }
            val destination = if (completed) {
                SplashDestination.HOME
            } else {
                SplashDestination.ONBOARDING
            }
            logger.d(TAG, "Resolved start destination=$destination")
            _uiState.value = SplashUiState(isChecking = false, destination = destination)
        }
    }

    private companion object {
        const val TAG = "[Splash]"
    }
}
