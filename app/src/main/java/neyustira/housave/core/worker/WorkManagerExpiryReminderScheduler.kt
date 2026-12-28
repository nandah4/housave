package neyustira.housave.core.worker

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.repository.ExpiryReminderScheduler
import neyustira.housave.domain.repository.ReminderWorkScheduler
import neyustira.housave.domain.usecase.ScheduleExpiryRemindersUseCase
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WorkManager-backed implementation of [ReminderWorkScheduler].
 * Each `(itemId, daysBefore)` pair uses a unique work name so re-saving an item
 * atomically replaces its pending alert without leaving duplicate jobs.
 */
@Singleton
class WorkManagerReminderWorkScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val logger: AppLogger
) : ReminderWorkScheduler {

    override suspend fun enqueueReminder(
        reminderId: String,
        itemId: String,
        daysBefore: Int,
        expiryDateUtcEpochMs: Long,
        delayMs: Long
    ): String {
        val workName = uniqueWorkName(itemId, daysBefore)
        val inputData = Data.Builder()
            .putString(ExpiryReminderWorker.KEY_ITEM_ID, itemId)
            .putString(ExpiryReminderWorker.KEY_REMINDER_ID, reminderId)
            .putInt(ExpiryReminderWorker.KEY_DAYS_BEFORE, daysBefore)
            .putLong(ExpiryReminderWorker.KEY_EXPIRY_DATE, expiryDateUtcEpochMs)
            .build()

        val request = OneTimeWorkRequestBuilder<ExpiryReminderWorker>()
            .setInitialDelay(delayMs.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .setInputData(inputData)
            .addTag(itemTag(itemId))
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(workName, ExistingWorkPolicy.REPLACE, request)

        logger.d(TAG, "Enqueued work=$workName delayMs=$delayMs")
        return request.id.toString()
    }

    override suspend fun cancelItemWork(itemId: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(itemTag(itemId))
    }

    companion object {
        fun uniqueWorkName(itemId: String, daysBefore: Int): String = "expiry_${itemId}_${daysBefore}"
        fun itemTag(itemId: String): String = "expiry_item_$itemId"
        private const val TAG = "[ExpiryReminder]"
    }
}

/**
 * Concrete [ExpiryReminderScheduler] replacing the Day 4 no-op placeholder.
 * Delegates planning and DB persistence to [ScheduleExpiryRemindersUseCase].
 */
@Singleton
class WorkManagerExpiryReminderScheduler @Inject constructor(
    private val scheduleExpiryRemindersUseCase: ScheduleExpiryRemindersUseCase
) : ExpiryReminderScheduler {

    override suspend fun scheduleForItem(itemId: String, expiryDate: Long?) {
        scheduleExpiryRemindersUseCase.scheduleForItem(itemId, expiryDate)
    }

    override suspend fun cancelForItem(itemId: String) {
        scheduleExpiryRemindersUseCase.cancelForItem(itemId)
    }
}
