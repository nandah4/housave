package neyustira.housave.domain.usecase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.ItemReminder
import neyustira.housave.domain.model.ReminderType
import neyustira.housave.domain.repository.PreferencesRepository
import neyustira.housave.domain.repository.ReminderRepository
import neyustira.housave.domain.repository.ReminderWorkScheduler
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

data class ReminderPlan(
    val daysBefore: Int,
    val triggerAtEpochMs: Long,
    val delayMs: Long
)

/**
 * Coordinates expiry reminder planning across database rows and background work.
 * Schedules reminders at 09:00 local time for H-30, H-7, H-1 merged with the
 * user's preferred default reminder day, skipping offsets already in the past.
 */
class ScheduleExpiryRemindersUseCase(
    private val reminderRepository: ReminderRepository,
    private val preferencesRepository: PreferencesRepository,
    private val reminderWorkScheduler: ReminderWorkScheduler,
    private val logger: AppLogger,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) {

    suspend fun scheduleForItem(
        itemId: String,
        expiryDateUtcEpochMs: Long?,
        defaultReminderDaysOverride: Int? = null
    ) {
        // Always cancel stale jobs and clear old rows first so edited or cleared
        // expiry dates never fire duplicate notifications.
        reminderWorkScheduler.cancelItemWork(itemId)
        reminderRepository.deleteRemindersForItem(itemId)

        if (expiryDateUtcEpochMs == null) {
            logger.d(TAG, "Cleared expiry reminders item=$itemId")
            return
        }

        val now = clock()
        val zoneId = zoneIdProvider()
        val defaultDays = defaultReminderDaysOverride
            ?: preferencesRepository.preferencesFlow.first().defaultReminderDays
        val plans = computeReminderPlans(
            expiryDateUtcEpochMs = expiryDateUtcEpochMs,
            defaultReminderDays = defaultDays,
            nowEpochMs = now,
            zoneId = zoneId
        )

        if (plans.isEmpty()) {
            logger.i(TAG, "No future expiry reminder offsets left item=$itemId")
            return
        }

        val reminders = plans.map { plan ->
            val reminderId = idGenerator()
            val workRequestId = reminderWorkScheduler.enqueueReminder(
                reminderId = reminderId,
                itemId = itemId,
                daysBefore = plan.daysBefore,
                expiryDateUtcEpochMs = expiryDateUtcEpochMs,
                delayMs = plan.delayMs
            )
            ItemReminder(
                id = reminderId,
                itemId = itemId,
                reminderType = ReminderType.EXPIRY,
                triggerAt = plan.triggerAtEpochMs,
                daysBefore = plan.daysBefore,
                workRequestId = workRequestId,
                isEnabled = true,
                isTriggered = false,
                createdAt = now,
                updatedAt = now
            )
        }

        reminderRepository.upsertReminders(reminders)
        logger.i(
            TAG,
            "Scheduled ${reminders.size} expiry reminders item=$itemId offsets=${plans.map { it.daysBefore }}"
        )
    }

    /**
     * Re-plans reminders for multiple `(itemId, expiryDateUtcEpochMs)` pairs.
     * Isolates per-item failures so one bad entry never blocks remaining alerts.
     */
    suspend fun rescheduleAllForItems(
        items: List<Pair<String, Long>>,
        defaultReminderDaysOverride: Int? = null
    ): Int {
        if (items.isEmpty()) return 0
        val resolvedDefaultDays = defaultReminderDaysOverride
            ?: preferencesRepository.preferencesFlow.first().defaultReminderDays
        var refreshedCount = 0
        items.forEach { (itemId, expiryDateUtcEpochMs) ->
            try {
                scheduleForItem(
                    itemId = itemId,
                    expiryDateUtcEpochMs = expiryDateUtcEpochMs,
                    defaultReminderDaysOverride = resolvedDefaultDays
                )
                refreshedCount++
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                logger.e(TAG, "Failed rescheduling expiry reminder item=$itemId", throwable)
            }
        }
        logger.i(TAG, "Rescheduled expiry reminders refreshed=$refreshedCount total=${items.size}")
        return refreshedCount
    }

    suspend fun cancelForItem(itemId: String) {
        reminderWorkScheduler.cancelItemWork(itemId)
        reminderRepository.deleteRemindersForItem(itemId)
        logger.i(TAG, "Cancelled expiry reminders item=$itemId")
    }

    companion object {
        val BASE_REMINDER_OFFSETS = listOf(30, 7, 1)
        const val REMINDER_HOUR_LOCAL = 9
        private const val TAG = "[ExpiryReminder]"

        fun computeReminderPlans(
            expiryDateUtcEpochMs: Long,
            defaultReminderDays: Int,
            nowEpochMs: Long,
            zoneId: ZoneId
        ): List<ReminderPlan> {
            val expiryLocalDate = Instant.ofEpochMilli(expiryDateUtcEpochMs)
                .atZone(ZoneOffset.UTC)
                .toLocalDate()

            val offsets = buildList {
                addAll(BASE_REMINDER_OFFSETS)
                if (defaultReminderDays > 0) add(defaultReminderDays)
            }.distinct().sortedDescending()

            val plans = offsets.mapNotNull { daysBefore ->
                val triggerDate = expiryLocalDate.minusDays(daysBefore.toLong())
                val triggerAtMs = triggerDate
                    .atTime(REMINDER_HOUR_LOCAL, 0)
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()
                val delayMs = triggerAtMs - nowEpochMs
                if (delayMs > 0L) {
                    ReminderPlan(
                        daysBefore = daysBefore,
                        triggerAtEpochMs = triggerAtMs,
                        delayMs = delayMs
                    )
                } else {
                    null
                }
            }

            if (plans.isNotEmpty()) return plans

            // If all advance offsets (including H-1) already passed (e.g., an item expiring
            // tomorrow logged after 09:00 AM), fall back to a single 09:00 AM alert on the
            // expiry date itself so urgent items are not dropped silently.
            val expiryDayTriggerMs = expiryLocalDate
                .atTime(REMINDER_HOUR_LOCAL, 0)
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()
            val fallbackDelayMs = expiryDayTriggerMs - nowEpochMs
            return if (fallbackDelayMs > 0L) {
                listOf(
                    ReminderPlan(
                        daysBefore = 0,
                        triggerAtEpochMs = expiryDayTriggerMs,
                        delayMs = fallbackDelayMs
                    )
                )
            } else {
                emptyList()
            }
        }
    }
}
