package neyustira.housave.data.scheduler

import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.repository.ExpiryReminderScheduler
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight Day 4 placeholder for [ExpiryReminderScheduler].
 * Keeps item save and delete flows decoupled from WorkManager until Day 6 wires the real worker.
 */
@Singleton
class NoOpExpiryReminderScheduler @Inject constructor(
    private val logger: AppLogger
) : ExpiryReminderScheduler {

    override suspend fun scheduleForItem(itemId: String, expiryDate: Long?) {
        logger.d(TAG, "Reminder scheduling deferred (no-op) item=$itemId hasExpiry=${expiryDate != null}")
    }

    override suspend fun cancelForItem(itemId: String) {
        logger.d(TAG, "Reminder cancellation deferred (no-op) item=$itemId")
    }

    private companion object {
        const val TAG = "[ExpiryReminder]"
    }
}
