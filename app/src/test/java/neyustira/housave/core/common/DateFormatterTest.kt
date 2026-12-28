package neyustira.housave.core.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class DateFormatterTest {

    private val jakarta = ZoneId.of("Asia/Jakarta")
    private val losAngeles = ZoneId.of("America/Los_Angeles")

    @Test
    fun `formatDateUtc preserves exact calendar date across positive and negative timezones`() {
        val march15Utc = LocalDate.of(2026, 3, 15)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        assertEquals("Mar 15, 2026", DateFormatter.formatDateUtc(march15Utc))
        assertEquals(
            "Mar 15, 2026",
            DateFormatter.formatDateLocal(march15Utc, zoneId = jakarta)
        )
        // UTC-8 renders UTC midnight as the previous calendar day locally, confirming why
        // Material 3 DatePicker values must always go through formatDateUtc.
        assertEquals(
            "Mar 14, 2026",
            DateFormatter.formatDateLocal(march15Utc, zoneId = losAngeles)
        )
    }

    @Test
    fun `daysUntilUtc computes day offsets against caller timezone`() {
        val targetUtc = LocalDate.of(2026, 3, 20)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val nowJakarta = LocalDateTime.of(2026, 3, 15, 23, 30)
            .atZone(jakarta)
            .toInstant()
            .toEpochMilli()
        val nowLa = LocalDateTime.of(2026, 3, 15, 9, 30)
            .atZone(losAngeles)
            .toInstant()
            .toEpochMilli()

        assertEquals(5L, DateFormatter.daysUntilUtc(targetUtc, nowJakarta, jakarta))
        assertEquals(5L, DateFormatter.daysUntilUtc(targetUtc, nowLa, losAngeles))
    }

    @Test
    fun `relativeTime formats just now, minutes, hours, yesterday, days ago, and older dates`() {
        val now = LocalDateTime.of(2026, 3, 15, 14, 0)
            .atZone(jakarta)
            .toInstant()
            .toEpochMilli()

        assertEquals(RelativeTime.JustNow, DateFormatter.relativeTime(now - 20_000L, now, jakarta))
        assertEquals(RelativeTime.MinutesAgo(1), DateFormatter.relativeTime(now - 60_000L, now, jakarta))
        assertEquals(RelativeTime.MinutesAgo(5), DateFormatter.relativeTime(now - 5 * 60_000L, now, jakarta))
        assertEquals(RelativeTime.HoursAgo(1), DateFormatter.relativeTime(now - 3_600_000L, now, jakarta))
        assertEquals(RelativeTime.HoursAgo(2), DateFormatter.relativeTime(now - 2 * 3_600_000L, now, jakarta))

        val yesterday = LocalDateTime.of(2026, 3, 14, 18, 0)
            .atZone(jakarta)
            .toInstant()
            .toEpochMilli()
        assertEquals(RelativeTime.Yesterday, DateFormatter.relativeTime(yesterday, now, jakarta))

        val threeDaysAgo = LocalDateTime.of(2026, 3, 12, 10, 0)
            .atZone(jakarta)
            .toInstant()
            .toEpochMilli()
        assertEquals(RelativeTime.DaysAgo(3), DateFormatter.relativeTime(threeDaysAgo, now, jakarta))

        val tenDaysAgo = LocalDateTime.of(2026, 3, 5, 10, 0)
            .atZone(jakarta)
            .toInstant()
            .toEpochMilli()
        assertEquals(
            RelativeTime.FormattedDate("Mar 5, 2026"),
            DateFormatter.relativeTime(tenDaysAgo, now, jakarta)
        )
    }

    @Test
    fun `relativeTime handles midnight boundary and future timestamps safely`() {
        val afterMidnight = LocalDateTime.of(2026, 3, 15, 0, 5)
            .atZone(jakarta)
            .toInstant()
            .toEpochMilli()
        val beforeMidnight = LocalDateTime.of(2026, 3, 14, 23, 55)
            .atZone(jakarta)
            .toInstant()
            .toEpochMilli()
        assertEquals(
            RelativeTime.MinutesAgo(10),
            DateFormatter.relativeTime(beforeMidnight, afterMidnight, jakarta)
        )

        val twoHoursEarlier = LocalDateTime.of(2026, 3, 14, 22, 0)
            .atZone(jakarta)
            .toInstant()
            .toEpochMilli()
        assertEquals(
            RelativeTime.Yesterday,
            DateFormatter.relativeTime(twoHoursEarlier, afterMidnight, jakarta)
        )

        val futureSameDay = afterMidnight + 10 * 60_000L
        assertEquals(
            RelativeTime.FormattedDate("Mar 15, 2026"),
            DateFormatter.relativeTime(futureSameDay, afterMidnight, jakarta)
        )

        val futureNextWeek = LocalDateTime.of(2026, 3, 22, 12, 0)
            .atZone(losAngeles)
            .toInstant()
            .toEpochMilli()
        assertEquals(
            RelativeTime.FormattedDate("Mar 22, 2026"),
            DateFormatter.relativeTime(futureNextWeek, afterMidnight, losAngeles)
        )
    }
}
