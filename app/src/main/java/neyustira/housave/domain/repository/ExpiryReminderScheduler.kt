package neyustira.housave.domain.repository

/**
 * Pure-Kotlin contract for scheduling or cancelling local expiry notifications.
 * Day 4 binds a lightweight no-op implementation; Day 6 replaces it with WorkManager.
 */
interface ExpiryReminderScheduler {
    suspend fun scheduleForItem(itemId: String, expiryDate: Long?)
    suspend fun cancelForItem(itemId: String)
}
