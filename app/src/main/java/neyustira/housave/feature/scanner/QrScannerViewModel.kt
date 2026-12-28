package neyustira.housave.feature.scanner

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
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
import neyustira.housave.domain.model.QrPayload
import neyustira.housave.domain.model.ScanContext
import neyustira.housave.domain.model.ScanResult
import neyustira.housave.domain.usecase.QrPayloadParser
import neyustira.housave.domain.usecase.ResolveScanUseCase
import neyustira.housave.navigation.QrScannerRoute
import neyustira.housave.navigation.ScanMode
import javax.inject.Inject

enum class ScanErrorType {
    ITEM_CODE_UNSUPPORTED,
    LOCATION_NOT_FOUND,
    UNRECOGNIZED,
    RESOLVE_FAILED
}

data class QrScannerUiState(
    val scanContext: ScanContext = ScanContext.OPEN_LOCATION,
    val isResolving: Boolean = false,
    val isPaused: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val isTorchEnabled: Boolean = false,
    val errorType: ScanErrorType? = null
)

sealed interface QrScannerAction {
    data class CodeDetected(val rawValue: String) : QrScannerAction
    data class UpdateFlashAvailability(val hasFlash: Boolean) : QrScannerAction
    data class CameraInitFailed(val cause: Throwable) : QrScannerAction
    data object ToggleTorch : QrScannerAction
    data object ScanAgain : QrScannerAction
}

sealed interface QrScannerUiEvent {
    data class OpenLocation(val locationId: String) : QrScannerUiEvent
    data class ReturnPickedLocation(val locationId: String) : QrScannerUiEvent
}

@HiltViewModel
class QrScannerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val qrPayloadParser: QrPayloadParser,
    private val resolveScanUseCase: ResolveScanUseCase,
    private val logger: AppLogger
) : ViewModel() {

    private val route: QrScannerRoute = savedStateHandle.toRoute()
    private val scanContext: ScanContext = when (runCatching { ScanMode.valueOf(route.mode) }.getOrNull()) {
        ScanMode.PICK_LOCATION -> ScanContext.PICK_LOCATION
        ScanMode.OPEN_LOCATION, null -> ScanContext.OPEN_LOCATION
    }

    private val _uiState = MutableStateFlow(QrScannerUiState(scanContext = scanContext))
    val uiState: StateFlow<QrScannerUiState> = _uiState.asStateFlow()

    private val _events = Channel<QrScannerUiEvent>(Channel.BUFFERED)
    val events: Flow<QrScannerUiEvent> = _events.receiveAsFlow()

    fun onAction(action: QrScannerAction) {
        when (action) {
            is QrScannerAction.CodeDetected -> handleCodeDetected(action.rawValue)
            is QrScannerAction.UpdateFlashAvailability -> {
                _uiState.update { state ->
                    state.copy(
                        hasFlashUnit = action.hasFlash,
                        isTorchEnabled = if (action.hasFlash) state.isTorchEnabled else false
                    )
                }
            }
            is QrScannerAction.CameraInitFailed -> {
                logger.e(TAG, "Failed initializing or binding CameraX preview", action.cause)
            }
            QrScannerAction.ToggleTorch -> {
                _uiState.update { state ->
                    if (!state.hasFlashUnit) state else state.copy(isTorchEnabled = !state.isTorchEnabled)
                }
            }
            QrScannerAction.ScanAgain -> {
                _uiState.update {
                    it.copy(isResolving = false, isPaused = false, errorType = null)
                }
            }
        }
    }

    private fun handleCodeDetected(rawValue: String) {
        val current = _uiState.value
        // Debounce repeated analyzer frames so one label triggers only a single DB lookup.
        if (current.isResolving || current.isPaused) return
        val cleaned = rawValue.trim()
        if (cleaned.isEmpty()) return

        _uiState.update { it.copy(isResolving = true, isPaused = true, errorType = null) }

        viewModelScope.launch {
            when (val result = resolveScanUseCase(cleaned, current.scanContext)) {
                is AppResult.Success -> handleScanResult(result.data, cleaned)
                is AppResult.Error -> {
                    logger.e(TAG, "Unexpected error while resolving QR scan", result.throwable)
                    _uiState.update {
                        it.copy(
                            isResolving = false,
                            isPaused = true,
                            errorType = ScanErrorType.RESOLVE_FAILED
                        )
                    }
                }
            }
        }
    }

    private suspend fun handleScanResult(result: ScanResult, rawValue: String) {
        when (result) {
            is ScanResult.LocationFound -> {
                _uiState.update { it.copy(isResolving = false) }
                val event = when (scanContext) {
                    ScanContext.OPEN_LOCATION -> QrScannerUiEvent.OpenLocation(result.locationId)
                    ScanContext.PICK_LOCATION -> QrScannerUiEvent.ReturnPickedLocation(result.locationId)
                }
                _events.send(event)
            }

            is ScanResult.ItemFound -> {
                _uiState.update {
                    it.copy(
                        isResolving = false,
                        isPaused = true,
                        errorType = ScanErrorType.ITEM_CODE_UNSUPPORTED
                    )
                }
            }

            is ScanResult.UnrecognizedCode -> {
                val errorType = when (qrPayloadParser.parse(rawValue)) {
                    is QrPayload.LocationCode -> ScanErrorType.LOCATION_NOT_FOUND
                    is QrPayload.ItemCode -> ScanErrorType.ITEM_CODE_UNSUPPORTED
                    is QrPayload.ExternalBarcode, null -> ScanErrorType.UNRECOGNIZED
                }
                logger.w(TAG, "Unactionable QR scanned errorType=${errorType.name}")
                _uiState.update {
                    it.copy(
                        isResolving = false,
                        isPaused = true,
                        errorType = errorType
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "[QrScanner]"
    }
}
