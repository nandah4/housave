package neyustira.housave.domain.repository

/**
 * Pure-Kotlin boundary for enqueueing and cancelling background expiry reminder jobs.
 * Implemented with WorkManager in `core/worker` so domain scheduling logic stays testable.
 */
interface ReminderWorkScheduler {
    suspend fun enqueueReminder(
        reminderId: String,
        itemId: String,
        daysBefore: Int,
        expiryDateUtcEpochMs: Long,
        delayMs: Long
    ): String

    suspend fun cancelItemWork(itemId: String)
}
