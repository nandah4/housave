package neyustira.housave.core.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Pure-Kotlin representation of a relative timestamp so Compose screens can resolve
 * localized text via `strings.xml` and plurals without hardcoding English copy here.
 */
sealed interface RelativeTime {
    data object JustNow : RelativeTime
    data class MinutesAgo(val minutes: Int) : RelativeTime
    data class HoursAgo(val hours: Int) : RelativeTime
    data object Yesterday : RelativeTime
    data class DaysAgo(val days: Int) : RelativeTime
    data class FormattedDate(val text: String) : RelativeTime
}

/**
 * Date and relative timestamp formatting helpers built on java.time (API 26+).
 * Date-only fields (purchase and expiry dates) use UTC because Material 3 DatePicker
 * reports selections at UTC midnight; formatting them in UTC avoids off-by-one shifts.
 */
object DateFormatter {
    private val dateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)

    fun formatDateUtc(epochMs: Long): String {
        val localDate = Instant.ofEpochMilli(epochMs).atZone(ZoneOffset.UTC).toLocalDate()
        return dateFormatter.format(localDate)
    }

    fun formatDateLocal(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val localDate = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
        return dateFormatter.format(localDate)
    }

    fun daysUntilUtc(
        targetEpochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val targetDate = Instant.ofEpochMilli(targetEpochMs).atZone(ZoneOffset.UTC).toLocalDate()
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        return ChronoUnit.DAYS.between(today, targetDate)
    }

    fun todayUtcMidnightEpochMs(zoneId: ZoneId = ZoneId.systemDefault()): Long {
        return LocalDate.now(zoneId).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    fun relativeTime(
        epochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): RelativeTime {
        val diffMs = nowEpochMs - epochMs
        val targetDate = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val daysBetween = ChronoUnit.DAYS.between(targetDate, today)

        return when {
            diffMs < 0L || daysBetween < 0L -> RelativeTime.FormattedDate(dateFormatter.format(targetDate))
            diffMs < 60_000L -> RelativeTime.JustNow
            diffMs < 3_600_000L -> {
                val minutes = (diffMs / 60_000L).toInt().coerceAtLeast(1)
                RelativeTime.MinutesAgo(minutes)
            }
            daysBetween == 0L -> {
                val hours = (diffMs / 3_600_000L).toInt().coerceAtLeast(1)
                RelativeTime.HoursAgo(hours)
            }
            daysBetween == 1L -> RelativeTime.Yesterday
            daysBetween in 2L..6L -> RelativeTime.DaysAgo(daysBetween.toInt())
            else -> RelativeTime.FormattedDate(dateFormatter.format(targetDate))
        }
    }
}
