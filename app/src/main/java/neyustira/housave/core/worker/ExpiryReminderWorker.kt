package neyustira.housave.core.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import neyustira.housave.core.common.DateFormatter
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.ReminderRepository

/**
 * Fires local expiry alerts scheduled by [WorkManagerExpiryReminderScheduler].
 * Re-validates the item against Room before posting so edited or deleted items
 * never trigger stale notifications.
 */
@HiltWorker
class ExpiryReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val itemRepository: ItemRepository,
    private val reminderRepository: ReminderRepository,
    private val notificationHelper: NotificationHelper,
    private val logger: AppLogger
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val itemId = inputData.getString(KEY_ITEM_ID)?.takeIf { it.isNotBlank() }
            ?: return Result.success()
        val reminderId = inputData.getString(KEY_REMINDER_ID)?.takeIf { it.isNotBlank() }
            ?: return Result.success()
        val daysBefore = inputData.getInt(KEY_DAYS_BEFORE, -1)
        val expectedExpiryDate = inputData.getLong(KEY_EXPIRY_DATE, -1L)

        val item = itemRepository.getItemById(itemId)
        if (item == null || item.deletedAt != null) {
            logger.d(TAG, "Skipping reminder=$reminderId because item=$itemId no longer exists")
            return Result.success()
        }

        val currentExpiry = item.expiryDate
        if (currentExpiry == null || (expectedExpiryDate > 0L && currentExpiry != expectedExpiryDate)) {
            logger.d(TAG, "Skipping reminder=$reminderId because expiry changed for item=$itemId")
            return Result.success()
        }

        val notificationId = (itemId.hashCode() * 31 + daysBefore).and(Int.MAX_VALUE)
        val formattedDate = DateFormatter.formatDateUtc(currentExpiry)
        val posted = notificationHelper.showExpiryReminderNotification(
            itemId = item.id,
            itemName = item.name,
            daysBefore = daysBefore.coerceAtLeast(1),
            expiryDateLabel = formattedDate,
            notificationId = notificationId
        )

        if (posted) {
            reminderRepository.markTriggered(reminderId, System.currentTimeMillis())
        }
        return Result.success()
    }

    companion object {
        const val KEY_ITEM_ID = "item_id"
        const val KEY_REMINDER_ID = "reminder_id"
        const val KEY_DAYS_BEFORE = "days_before"
        const val KEY_EXPIRY_DATE = "expiry_date"
        private const val TAG = "[ExpiryWorker]"
    }
}
