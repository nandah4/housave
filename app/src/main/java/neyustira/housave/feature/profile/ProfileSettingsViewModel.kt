package neyustira.housave.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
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
import neyustira.housave.data.backup.BackupArchiveFacade
import neyustira.housave.domain.model.AppPreferences
import neyustira.housave.domain.model.BackupError
import neyustira.housave.domain.model.BackupLog
import neyustira.housave.domain.repository.BackupLogRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.PreferencesRepository
import neyustira.housave.domain.usecase.ScheduleExpiryRemindersUseCase
import javax.inject.Inject

enum class BackupErrorReason {
    INVALID_ARCHIVE,
    MISSING_DATABASE,
    CORRUPTED_DATABASE,
    CHECKSUM_MISMATCH,
    PATH_TRAVERSAL,
    IO_FAILURE,
    GENERIC
}

data class PendingRestoreSelection(
    val uriString: String,
    val fileName: String
)

data class ProfileSettingsUiState(
    val lastBackupAt: Long? = null,
    val activeItemCount: Int = 0,
    val showBackupReminder: Boolean = false,
    val defaultReminderDays: Int = AppPreferences.DEFAULT_REMINDER_DAYS,
    val recentLogs: List<BackupLog> = emptyList(),
    val isExporting: Boolean = false,
    val isRestoring: Boolean = false,
    val pendingRestoreSelection: PendingRestoreSelection? = null,
    val showRestartRequiredDialog: Boolean = false
)

sealed interface ProfileSettingsAction {
    data class ExportBackupSelected(val targetUriString: String, val suggestedFileName: String) : ProfileSettingsAction
    data class RestoreFileSelected(val sourceUriString: String, val fileName: String) : ProfileSettingsAction
    data object DismissRestoreConfirmDialog : ProfileSettingsAction
    data object ConfirmRestore : ProfileSettingsAction
    data class UpdateDefaultReminderDays(val days: Int) : ProfileSettingsAction
}

sealed interface ProfileSettingsUiEvent {
    data class BackupExported(val sizeBytes: Long, val itemCount: Int) : ProfileSettingsUiEvent
    data class BackupFailed(val reason: BackupErrorReason) : ProfileSettingsUiEvent
    data class ReminderDaysUpdated(val days: Int, val refreshedCount: Int = 0) : ProfileSettingsUiEvent
}

@HiltViewModel
class ProfileSettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val backupLogRepository: BackupLogRepository,
    private val backupArchiveFacade: BackupArchiveFacade,
    private val itemRepository: ItemRepository,
    private val scheduleExpiryRemindersUseCase: ScheduleExpiryRemindersUseCase,
    private val logger: AppLogger
) : ViewModel() {

    internal var clock: () -> Long = { System.currentTimeMillis() }

    private val _uiState = MutableStateFlow(ProfileSettingsUiState())
    val uiState: StateFlow<ProfileSettingsUiState> = _uiState.asStateFlow()

    private val _events = Channel<ProfileSettingsUiEvent>(Channel.BUFFERED)
    val events: Flow<ProfileSettingsUiEvent> = _events.receiveAsFlow()

    init {
        observePreferences()
        observeBackupHistory()
        observeActiveItemCount()
    }

    fun suggestBackupFileName(): String = backupArchiveFacade.suggestBackupFileName()

    fun onAction(action: ProfileSettingsAction) {
        when (action) {
            is ProfileSettingsAction.ExportBackupSelected -> {
                exportBackup(action.targetUriString, action.suggestedFileName)
            }
            is ProfileSettingsAction.RestoreFileSelected -> {
                _uiState.update {
                    it.copy(
                        pendingRestoreSelection = PendingRestoreSelection(
                            uriString = action.sourceUriString,
                            fileName = action.fileName
                        )
                    )
                }
            }
            ProfileSettingsAction.DismissRestoreConfirmDialog -> {
                if (!_uiState.value.isRestoring) {
                    _uiState.update { it.copy(pendingRestoreSelection = null) }
                }
            }
            ProfileSettingsAction.ConfirmRestore -> confirmRestore()
            is ProfileSettingsAction.UpdateDefaultReminderDays -> updateReminderDays(action.days)
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow
                .catch { throwable ->
                    if (throwable is CancellationException) throw throwable
                    logger.w(TAG, "Failed observing preferences", throwable)
                }
                .collect { prefs ->
                    _uiState.update { state ->
                        state.copy(
                            lastBackupAt = prefs.lastBackupAt,
                            defaultReminderDays = prefs.defaultReminderDays,
                            showBackupReminder = shouldShowBackupReminder(
                                activeItemCount = state.activeItemCount,
                                lastBackupAt = prefs.lastBackupAt,
                                nowEpochMs = clock()
                            )
                        )
                    }
                }
        }
    }

    private fun observeActiveItemCount() {
        viewModelScope.launch {
            itemRepository.observeActiveItemCount()
                .catch { throwable ->
                    if (throwable is CancellationException) throw throwable
                    logger.w(TAG, "Failed observing active item count", throwable)
                }
                .collect { count ->
                    _uiState.update { state ->
                        state.copy(
                            activeItemCount = count,
                            showBackupReminder = shouldShowBackupReminder(
                                activeItemCount = count,
                                lastBackupAt = state.lastBackupAt,
                                nowEpochMs = clock()
                            )
                        )
                    }
                }
        }
    }

    private fun observeBackupHistory() {
        viewModelScope.launch {
            backupLogRepository.observeBackupLogs()
                .catch { throwable ->
                    if (throwable is CancellationException) throw throwable
                    logger.w(TAG, "Failed observing backup logs", throwable)
                }
                .collect { logs ->
                    _uiState.update { it.copy(recentLogs = logs.take(MAX_HISTORY_ENTRIES)) }
                }
        }
    }

    private fun exportBackup(targetUriString: String, suggestedFileName: String) {
        if (_uiState.value.isExporting || _uiState.value.isRestoring) return
        _uiState.update { it.copy(isExporting = true) }

        viewModelScope.launch {
            val result = backupArchiveFacade.exportBackup(
                targetUriString = targetUriString,
                suggestedFileName = suggestedFileName
            )
            _uiState.update { it.copy(isExporting = false) }
            when (result) {
                is AppResult.Success -> {
                    _events.send(
                        ProfileSettingsUiEvent.BackupExported(
                            sizeBytes = result.data.sizeBytes,
                            itemCount = result.data.itemCount
                        )
                    )
                }
                is AppResult.Error -> {
                    _events.send(
                        ProfileSettingsUiEvent.BackupFailed(mapBackupError(result.throwable))
                    )
                }
            }
        }
    }

    private fun confirmRestore() {
        val selection = _uiState.value.pendingRestoreSelection ?: return
        if (_uiState.value.isRestoring || _uiState.value.isExporting) return
        _uiState.update { it.copy(isRestoring = true) }

        viewModelScope.launch {
            val result = backupArchiveFacade.restoreBackup(
                sourceUriString = selection.uriString,
                fileName = selection.fileName
            )
            when (result) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isRestoring = false,
                            pendingRestoreSelection = null,
                            showRestartRequiredDialog = true
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isRestoring = false,
                            pendingRestoreSelection = null
                        )
                    }
                    _events.send(
                        ProfileSettingsUiEvent.BackupFailed(mapBackupError(result.throwable))
                    )
                }
            }
        }
    }

    private fun updateReminderDays(days: Int) {
        if (days !in REMINDER_DAY_OPTIONS || days == _uiState.value.defaultReminderDays) return
        viewModelScope.launch {
            try {
                preferencesRepository.setDefaultReminderDays(days)
                val itemsWithExpiry = itemRepository.getActiveItemsWithExpiry()
                    .mapNotNull { item -> item.expiryDate?.let { expiry -> item.id to expiry } }
                val refreshedCount = scheduleExpiryRemindersUseCase.rescheduleAllForItems(
                    items = itemsWithExpiry,
                    defaultReminderDaysOverride = days
                )
                _events.send(ProfileSettingsUiEvent.ReminderDaysUpdated(days, refreshedCount))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                logger.e(TAG, "Failed updating default reminder days=$days", throwable)
            }
        }
    }

    private fun mapBackupError(throwable: Throwable): BackupErrorReason = when (throwable) {
        is BackupError.InvalidArchive -> BackupErrorReason.INVALID_ARCHIVE
        is BackupError.MissingDatabase -> BackupErrorReason.MISSING_DATABASE
        is BackupError.CorruptedDatabase -> BackupErrorReason.CORRUPTED_DATABASE
        is BackupError.ChecksumMismatch -> BackupErrorReason.CHECKSUM_MISMATCH
        is BackupError.PathTraversalDetected -> BackupErrorReason.PATH_TRAVERSAL
        is BackupError.IoFailure -> BackupErrorReason.IO_FAILURE
        else -> BackupErrorReason.GENERIC
    }

    companion object {
        val REMINDER_DAY_OPTIONS: List<Int> = listOf(3, 7, 14, 30)
        const val MAX_HISTORY_ENTRIES = 5
        const val BACKUP_REMINDER_MIN_ITEMS = 15
        const val BACKUP_REMINDER_MAX_AGE_MS = 30L * 86_400_000L
        private const val TAG = "[ProfileSettings]"

        fun shouldShowBackupReminder(
            activeItemCount: Int,
            lastBackupAt: Long?,
            nowEpochMs: Long
        ): Boolean {
            if (activeItemCount < BACKUP_REMINDER_MIN_ITEMS) return false
            return lastBackupAt == null || (nowEpochMs - lastBackupAt) >= BACKUP_REMINDER_MAX_AGE_MS
        }
    }
}
