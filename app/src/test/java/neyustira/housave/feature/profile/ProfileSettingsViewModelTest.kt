package neyustira.housave.feature.profile

import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.data.backup.BackupArchiveFacade
import neyustira.housave.domain.model.AppPreferences
import neyustira.housave.domain.model.BackupError
import neyustira.housave.domain.model.BackupLog
import neyustira.housave.domain.model.BackupResult
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.RestoreResult
import neyustira.housave.domain.repository.BackupLogRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.PreferencesRepository
import neyustira.housave.domain.usecase.ScheduleExpiryRemindersUseCase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileSettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val preferencesFlow = MutableStateFlow(AppPreferences(defaultReminderDays = 7))
    private val logsFlow = MutableStateFlow<List<BackupLog>>(emptyList())
    private val activeItemCountFlow = MutableStateFlow(0)

    private val preferencesRepository: PreferencesRepository = mockk(relaxed = true)
    private val backupLogRepository: BackupLogRepository = mockk()
    private val backupArchiveFacade: BackupArchiveFacade = mockk()
    private val itemRepository: ItemRepository = mockk()
    private val scheduleExpiryRemindersUseCase: ScheduleExpiryRemindersUseCase = mockk()
    private val logger: AppLogger = mockk(relaxed = true)

    private fun createViewModel(nowEpochMs: Long = 1_800_000_000_000L) = ProfileSettingsViewModel(
        preferencesRepository = preferencesRepository,
        backupLogRepository = backupLogRepository,
        backupArchiveFacade = backupArchiveFacade,
        itemRepository = itemRepository,
        scheduleExpiryRemindersUseCase = scheduleExpiryRemindersUseCase,
        logger = logger
    ).also {
        it.clock = { nowEpochMs }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { preferencesRepository.preferencesFlow } returns preferencesFlow
        every { backupLogRepository.observeBackupLogs() } returns logsFlow
        every { itemRepository.observeActiveItemCount() } returns activeItemCountFlow
        every { backupArchiveFacade.suggestBackupFileName(any(), any()) } returns "housave-backup.zip"
        coEvery { itemRepository.getActiveItemsWithExpiry() } returns emptyList()
        coEvery { scheduleExpiryRemindersUseCase.rescheduleAllForItems(any(), any()) } returns 0
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun updateReminderDays_persistsSelectionReschedulesActiveItemsAndEmitsEvent() = runTest {
        val expiringItem = Item(
            id = "item-exp-1",
            locationId = "loc-1",
            name = "Milk",
            expiryDate = 1_800_000_000_000L,
            createdAt = 1L,
            updatedAt = 1L
        )
        coEvery { itemRepository.getActiveItemsWithExpiry() } returns listOf(expiringItem)
        coEvery {
            scheduleExpiryRemindersUseCase.rescheduleAllForItems(
                items = listOf("item-exp-1" to 1_800_000_000_000L),
                defaultReminderDaysOverride = 14
            )
        } returns 1

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(ProfileSettingsAction.UpdateDefaultReminderDays(14))
            advanceUntilIdle()
            val event = awaitItem()
            assertEquals(ProfileSettingsUiEvent.ReminderDaysUpdated(days = 14, refreshedCount = 1), event)
            cancelAndIgnoreRemainingEvents()
        }

        coVerify(exactly = 1) { preferencesRepository.setDefaultReminderDays(14) }
        coVerify(exactly = 1) {
            scheduleExpiryRemindersUseCase.rescheduleAllForItems(
                items = listOf("item-exp-1" to 1_800_000_000_000L),
                defaultReminderDaysOverride = 14
            )
        }
    }

    @Test
    fun exportBackup_emitsSuccessEventAndClearsLoadingFlag() = runTest {
        coEvery {
            backupArchiveFacade.exportBackup(any(), any(), any())
        } returns AppResult.Success(
            BackupResult(
                fileName = "backup.zip",
                sizeBytes = 2048L,
                itemCount = 5,
                createdAt = 100L
            )
        )

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(ProfileSettingsAction.ExportBackupSelected("content://doc/1", "backup.zip"))
            advanceUntilIdle()
            val event = awaitItem()
            assertEquals(ProfileSettingsUiEvent.BackupExported(2048L, 5), event)
            cancelAndIgnoreRemainingEvents()
        }

        assertFalse(viewModel.uiState.value.isExporting)
    }

    @Test
    fun confirmRestore_successShowsRestartRequiredDialog() = runTest {
        coEvery {
            backupArchiveFacade.restoreBackup(any(), any(), any())
        } returns AppResult.Success(
            RestoreResult(fileName = "backup.zip", sizeBytes = 4096L, itemCount = 10)
        )

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(ProfileSettingsAction.RestoreFileSelected("content://doc/2", "backup.zip"))
        assertEquals("backup.zip", viewModel.uiState.value.pendingRestoreSelection?.fileName)

        viewModel.onAction(ProfileSettingsAction.ConfirmRestore)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.pendingRestoreSelection)
        assertFalse(viewModel.uiState.value.isRestoring)
        assertTrue(viewModel.uiState.value.showRestartRequiredDialog)
    }

    @Test
    fun confirmRestore_failureEmitsMappedErrorWithoutRestartDialog() = runTest {
        coEvery {
            backupArchiveFacade.restoreBackup(any(), any(), any())
        } returns AppResult.Error(BackupError.ChecksumMismatch())

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onAction(ProfileSettingsAction.RestoreFileSelected("content://doc/3", "bad.zip"))
            viewModel.onAction(ProfileSettingsAction.ConfirmRestore)
            advanceUntilIdle()

            val event = awaitItem()
            assertEquals(
                ProfileSettingsUiEvent.BackupFailed(BackupErrorReason.CHECKSUM_MISMATCH),
                event
            )
            cancelAndIgnoreRemainingEvents()
        }

        assertFalse(viewModel.uiState.value.showRestartRequiredDialog)
        assertNull(viewModel.uiState.value.pendingRestoreSelection)
    }

    @Test
    fun backupReminder_hiddenBelow15ItemsEvenWithoutBackup() = runTest {
        preferencesFlow.value = AppPreferences(lastBackupAt = null)
        activeItemCountFlow.value = 14

        val viewModel = createViewModel()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showBackupReminder)
    }

    @Test
    fun backupReminder_shownAt15ItemsWhenNeverBackedUp() = runTest {
        preferencesFlow.value = AppPreferences(lastBackupAt = null)
        activeItemCountFlow.value = 15

        val viewModel = createViewModel()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showBackupReminder)
    }

    @Test
    fun backupReminder_hiddenWhenLastBackupWithin30Days() = runTest {
        val nowMs = 1_800_000_000_000L
        val twentyNineDaysAgo = nowMs - (29L * 86_400_000L)
        preferencesFlow.value = AppPreferences(lastBackupAt = twentyNineDaysAgo)
        activeItemCountFlow.value = 25

        val viewModel = createViewModel(nowEpochMs = nowMs)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showBackupReminder)
    }

    @Test
    fun backupReminder_shownWhenLastBackupIs30DaysOrOlder() = runTest {
        val nowMs = 1_800_000_000_000L
        val thirtyDaysAgo = nowMs - (30L * 86_400_000L)
        preferencesFlow.value = AppPreferences(lastBackupAt = thirtyDaysAgo)
        activeItemCountFlow.value = 20

        val viewModel = createViewModel(nowEpochMs = nowMs)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showBackupReminder)
    }
}
