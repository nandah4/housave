package neyustira.housave.data.backup

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.BackupActionType
import neyustira.housave.domain.model.BackupLog
import neyustira.housave.domain.model.BackupProvider
import neyustira.housave.domain.model.BackupStatus
import neyustira.housave.domain.repository.BackupLogRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.PreferencesRepository
import neyustira.housave.domain.repository.WidgetRefresher
import neyustira.housave.domain.usecase.ScheduleExpiryRemindersUseCase
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Completes deferred housekeeping on the first cold start after a ZIP restore
 * so FTS, WorkManager alerts, backup logs, and widgets all attach to the new Room DB.
 */
@Singleton
class PostRestoreInitializer @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val itemRepository: ItemRepository,
    private val locationRepository: LocationRepository,
    private val backupLogRepository: BackupLogRepository,
    private val scheduleExpiryRemindersUseCase: ScheduleExpiryRemindersUseCase,
    private val widgetRefresher: WidgetRefresher,
    private val dispatchers: DispatcherProvider,
    private val logger: AppLogger
) {

    suspend fun runIfPending() = withContext(dispatchers.io) {
        val pending = preferencesRepository.getPendingRestoreHousekeeping() ?: return@withContext
        logger.i(TAG, "Running post-restore housekeeping sizeBytes=${pending.sizeBytes}")

        try {
            runStep("rebuild_fts") {
                itemRepository.rebuildFtsIndex()
            }

            val allItems = itemRepository.observeAllItemsWithDetails().first()
            val activeItemCount = allItems.size
            val locationCount = locationRepository.observeAllLocations().first().size

            runStep("reschedule_reminders") {
                allItems.forEach { details ->
                    val expiryDate = details.item.expiryDate
                    if (expiryDate != null) {
                        scheduleExpiryRemindersUseCase.scheduleForItem(
                            itemId = details.item.id,
                            expiryDateUtcEpochMs = expiryDate
                        )
                    }
                }
            }

            runStep("insert_restore_log") {
                backupLogRepository.insertLog(
                    BackupLog(
                        id = UUID.randomUUID().toString(),
                        provider = BackupProvider.LOCAL_ZIP,
                        actionType = BackupActionType.RESTORE,
                        status = BackupStatus.SUCCESS,
                        fileName = pending.fileName,
                        sizeBytes = pending.sizeBytes,
                        itemCount = activeItemCount,
                        createdAt = pending.restoredAt
                    )
                )
            }

            runStep("update_last_backup_at") {
                preferencesRepository.setLastBackupAt(pending.restoredAt)
            }

            // Ensure a restore onto a fresh install opens straight into Home rather than Onboarding.
            if (activeItemCount > 0 || locationCount > 0) {
                runStep("mark_onboarding_completed") {
                    preferencesRepository.setOnboardingCompleted(true)
                }
            }

            runStep("refresh_widgets") {
                widgetRefresher.refreshAll()
            }

            logger.i(
                TAG,
                "Post-restore housekeeping complete items=$activeItemCount locations=$locationCount"
            )
        } finally {
            // Always clear the flag so a non-fatal step error never traps startup in a loop.
            preferencesRepository.setPendingRestoreHousekeeping(null)
        }
    }

    private inline fun runStep(name: String, block: () -> Unit) {
        try {
            block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            logger.e(TAG, "Post-restore step failed step=$name", throwable)
        }
    }

    private companion object {
        const val TAG = "[BackupEngine]"
    }
}
