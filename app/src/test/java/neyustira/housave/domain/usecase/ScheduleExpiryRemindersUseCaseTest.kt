package neyustira.housave.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.AppPreferences
import neyustira.housave.domain.model.ItemReminder
import neyustira.housave.domain.repository.PreferencesRepository
import neyustira.housave.domain.repository.ReminderRepository
import neyustira.housave.domain.repository.ReminderWorkScheduler
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class ScheduleExpiryRemindersUseCaseTest {

    private val reminderRepository: ReminderRepository = mockk(relaxed = true)
    private val preferencesRepository: PreferencesRepository = mockk()
    private val reminderWorkScheduler: ReminderWorkScheduler = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)

    private val fixedZone = ZoneId.of("UTC")
    private val nowMs = LocalDate.of(2026, 1, 10)
        .atTime(8, 0)
        .atZone(fixedZone)
        .toInstant()
        .toEpochMilli()

    private var idCounter = 0

    private fun buildUseCase() = ScheduleExpiryRemindersUseCase(
        reminderRepository = reminderRepository,
        preferencesRepository = preferencesRepository,
        reminderWorkScheduler = reminderWorkScheduler,
        logger = logger,
        idGenerator = { "rem-${++idCounter}" },
        clock = { nowMs },
        zoneIdProvider = { fixedZone }
    )

    @Test
    fun `schedules H-30 H-7 H-1 merged with custom default day at 09-00 local time`() = runTest {
        every { preferencesRepository.preferencesFlow } returns flowOf(
            AppPreferences(defaultReminderDays = 14)
        )
        coEvery {
            reminderWorkScheduler.enqueueReminder(any(), any(), any(), any(), any())
        } returns "work-1"

        val expiryUtcMs = LocalDate.of(2026, 3, 15)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val savedSlot = slot<List<ItemReminder>>()
        coEvery { reminderRepository.upsertReminders(capture(savedSlot)) } returns Unit

        buildUseCase().scheduleForItem("item-1", expiryUtcMs)

        coVerify(exactly = 1) { reminderWorkScheduler.cancelItemWork("item-1") }
        coVerify(exactly = 1) { reminderRepository.deleteRemindersForItem("item-1") }

        val reminders = savedSlot.captured
        assertEquals(listOf(30, 14, 7, 1), reminders.map { it.daysBefore })

        val expected30Trigger = LocalDate.of(2026, 2, 13)
            .atTime(9, 0)
            .atZone(fixedZone)
            .toInstant()
            .toEpochMilli()
        assertEquals(expected30Trigger, reminders.first().triggerAt)
    }

    @Test
    fun `skips reminder offsets that are already in the past`() = runTest {
        every { preferencesRepository.preferencesFlow } returns flowOf(
            AppPreferences(defaultReminderDays = 7)
        )
        coEvery {
            reminderWorkScheduler.enqueueReminder(any(), any(), any(), any(), any())
        } returns "work-2"

        // Expiry is 5 days away from 2026-01-10 08:00 -> only H-1 (2026-01-14 09:00) is in the future.
        val expiryUtcMs = LocalDate.of(2026, 1, 15)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val savedSlot = slot<List<ItemReminder>>()
        coEvery { reminderRepository.upsertReminders(capture(savedSlot)) } returns Unit

        buildUseCase().scheduleForItem("item-2", expiryUtcMs)

        assertEquals(listOf(1), savedSlot.captured.map { it.daysBefore })
    }

    @Test
    fun `cancels existing work and deletes rows when expiryDate is cleared`() = runTest {
        buildUseCase().scheduleForItem("item-3", null)

        coVerify(exactly = 1) { reminderWorkScheduler.cancelItemWork("item-3") }
        coVerify(exactly = 1) { reminderRepository.deleteRemindersForItem("item-3") }
        coVerify(exactly = 0) { reminderWorkScheduler.enqueueReminder(any(), any(), any(), any(), any()) }
        coVerify(exactly = 0) { reminderRepository.upsertReminders(any()) }
    }

    @Test
    fun `does not insert or enqueue anything when all offsets are past`() = runTest {
        every { preferencesRepository.preferencesFlow } returns flowOf(
            AppPreferences(defaultReminderDays = 7)
        )

        // Yesterday is fully past (including the H-0 09:00 fallback).
        val pastExpiryUtcMs = LocalDate.of(2026, 1, 9)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        buildUseCase().scheduleForItem("item-4", pastExpiryUtcMs)

        coVerify(exactly = 1) { reminderWorkScheduler.cancelItemWork("item-4") }
        coVerify(exactly = 1) { reminderRepository.deleteRemindersForItem("item-4") }
        coVerify(exactly = 0) { reminderWorkScheduler.enqueueReminder(any(), any(), any(), any(), any()) }
        coVerify(exactly = 0) { reminderRepository.upsertReminders(any()) }
    }

    @Test
    fun `falls back to H-0 at 09-00 when item expires tomorrow and H-1 already passed`() {
        val afterNineTodayMs = LocalDate.of(2026, 1, 10)
            .atTime(14, 0)
            .atZone(fixedZone)
            .toInstant()
            .toEpochMilli()
        val tomorrowUtcMs = LocalDate.of(2026, 1, 11)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val plans = ScheduleExpiryRemindersUseCase.computeReminderPlans(
            expiryDateUtcEpochMs = tomorrowUtcMs,
            defaultReminderDays = 7,
            nowEpochMs = afterNineTodayMs,
            zoneId = fixedZone
        )

        assertEquals(listOf(0), plans.map { it.daysBefore })
        val expectedTriggerMs = LocalDate.of(2026, 1, 11)
            .atTime(9, 0)
            .atZone(fixedZone)
            .toInstant()
            .toEpochMilli()
        assertEquals(expectedTriggerMs, plans.first().triggerAtEpochMs)
    }

    @Test
    fun `falls back to H-0 today at 09-00 when item expires today before 09-00`() {
        val earlyTodayMs = LocalDate.of(2026, 1, 10)
            .atTime(7, 0)
            .atZone(fixedZone)
            .toInstant()
            .toEpochMilli()
        val todayUtcMs = LocalDate.of(2026, 1, 10)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val plans = ScheduleExpiryRemindersUseCase.computeReminderPlans(
            expiryDateUtcEpochMs = todayUtcMs,
            defaultReminderDays = 7,
            nowEpochMs = earlyTodayMs,
            zoneId = fixedZone
        )

        assertEquals(listOf(0), plans.map { it.daysBefore })
        val expectedTriggerMs = LocalDate.of(2026, 1, 10)
            .atTime(9, 0)
            .atZone(fixedZone)
            .toInstant()
            .toEpochMilli()
        assertEquals(expectedTriggerMs, plans.first().triggerAtEpochMs)
    }

    @Test
    fun `does not add H-0 fallback when H-1 is still in the future`() {
        val tomorrowUtcMs = LocalDate.of(2026, 1, 11)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val plans = ScheduleExpiryRemindersUseCase.computeReminderPlans(
            expiryDateUtcEpochMs = tomorrowUtcMs,
            defaultReminderDays = 7,
            nowEpochMs = nowMs, // 2026-01-10 08:00 UTC -> H-1 at 09:00 is still future
            zoneId = fixedZone
        )

        assertEquals(listOf(1), plans.map { it.daysBefore })
    }

    @Test
    fun `returns empty plans when item expires today after 09-00`() {
        val afterNineTodayMs = LocalDate.of(2026, 1, 10)
            .atTime(10, 0)
            .atZone(fixedZone)
            .toInstant()
            .toEpochMilli()
        val todayUtcMs = LocalDate.of(2026, 1, 10)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val plans = ScheduleExpiryRemindersUseCase.computeReminderPlans(
            expiryDateUtcEpochMs = todayUtcMs,
            defaultReminderDays = 7,
            nowEpochMs = afterNineTodayMs,
            zoneId = fixedZone
        )

        assertEquals(emptyList<ReminderPlan>(), plans)
    }

    @Test
    fun `rescheduleAllForItems isolates per-item errors and applies override`() = runTest {
        val futureExpiryMs = LocalDate.of(2026, 3, 15)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        coEvery { reminderWorkScheduler.cancelItemWork("bad-item") } throws IllegalStateException("wm error")
        coEvery { reminderWorkScheduler.cancelItemWork("good-item") } returns Unit
        coEvery {
            reminderWorkScheduler.enqueueReminder(any(), "good-item", any(), any(), any())
        } returns "work-good"

        val refreshed = buildUseCase().rescheduleAllForItems(
            items = listOf(
                "bad-item" to futureExpiryMs,
                "good-item" to futureExpiryMs
            ),
            defaultReminderDaysOverride = 14
        )

        assertEquals(1, refreshed)
        coVerify(exactly = 1) {
            reminderWorkScheduler.enqueueReminder(any(), "good-item", 14, futureExpiryMs, any())
        }
    }
}
