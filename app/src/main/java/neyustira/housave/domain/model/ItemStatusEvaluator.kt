package neyustira.housave.domain.model

import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

enum class StockState {
    NOT_TRACKED,
    OUT_OF_STOCK,
    LOW_STOCK,
    IN_STOCK
}

enum class ExpiryState {
    NONE,
    EXPIRED,
    EXPIRES_TODAY,
    EXPIRING_SOON_7D,
    EXPIRING_SOON_30D,
    SAFE
}

data class ExpiryEvaluation(
    val state: ExpiryState,
    val daysRemaining: Long? = null
) {
    val isUrgentOrSoon: Boolean
        get() = state == ExpiryState.EXPIRED ||
            state == ExpiryState.EXPIRES_TODAY ||
            state == ExpiryState.EXPIRING_SOON_7D ||
            state == ExpiryState.EXPIRING_SOON_30D
}

/**
 * Pure-Kotlin evaluator shared by Home, Restock & Expiry, Item Detail, and Item Cards
 * so stock and expiry states never drift apart across screens.
 *
 * All expiry comparisons operate on UTC calendar dates because Material 3 DatePicker
 * emits selections at UTC midnight.
 */
object ItemStatusEvaluator {

    const val EXPIRING_URGENT_DAYS: Long = 7L
    const val EXPIRING_SOON_DAYS: Long = 30L
    const val MILLIS_PER_DAY: Long = 86_400_000L

    fun evaluateStock(item: Item): StockState {
        if (!item.isConsumable) return StockState.NOT_TRACKED
        return when {
            item.quantity <= 0 -> StockState.OUT_OF_STOCK
            item.minQuantity != null && item.quantity <= item.minQuantity -> StockState.LOW_STOCK
            else -> StockState.IN_STOCK
        }
    }

    fun needsRestock(item: Item): Boolean {
        val stockState = evaluateStock(item)
        return stockState == StockState.OUT_OF_STOCK || stockState == StockState.LOW_STOCK
    }

    fun evaluateExpiry(
        expiryDateUtcEpochMs: Long?,
        todayUtcMidnightEpochMs: Long
    ): ExpiryEvaluation {
        if (expiryDateUtcEpochMs == null) {
            return ExpiryEvaluation(state = ExpiryState.NONE, daysRemaining = null)
        }
        val targetDate = Instant.ofEpochMilli(expiryDateUtcEpochMs).atZone(ZoneOffset.UTC).toLocalDate()
        val todayDate = Instant.ofEpochMilli(todayUtcMidnightEpochMs).atZone(ZoneOffset.UTC).toLocalDate()
        val days = ChronoUnit.DAYS.between(todayDate, targetDate)

        val state = when {
            days < 0L -> ExpiryState.EXPIRED
            days == 0L -> ExpiryState.EXPIRES_TODAY
            days <= EXPIRING_URGENT_DAYS -> ExpiryState.EXPIRING_SOON_7D
            days <= EXPIRING_SOON_DAYS -> ExpiryState.EXPIRING_SOON_30D
            else -> ExpiryState.SAFE
        }
        return ExpiryEvaluation(state = state, daysRemaining = days)
    }

    fun isExpiringWithinDays(
        expiryDateUtcEpochMs: Long?,
        todayUtcMidnightEpochMs: Long,
        maxDays: Long = EXPIRING_SOON_DAYS
    ): Boolean {
        val evaluation = evaluateExpiry(expiryDateUtcEpochMs, todayUtcMidnightEpochMs)
        val days = evaluation.daysRemaining ?: return false
        return days <= maxDays
    }

    /**
     * Returns the inclusive end-of-day UTC epoch (`23:59:59.999`) for `today + maxDays`
     * so SQLite `expiry_date <= :untilEpochMs` matches non-midnight timestamps on day 30
     * consistently with [isExpiringWithinDays].
     */
    fun expiringUntilEpochMs(
        todayUtcMidnightEpochMs: Long,
        maxDays: Long = EXPIRING_SOON_DAYS
    ): Long {
        val todayDate = Instant.ofEpochMilli(todayUtcMidnightEpochMs).atZone(ZoneOffset.UTC).toLocalDate()
        return todayDate.plusDays(maxDays + 1L).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() - 1L
    }

    fun matchesFilter(
        itemWithDetails: ItemWithDetails,
        filter: ItemFilter,
        todayUtcMidnightEpochMs: Long
    ): Boolean {
        val item = itemWithDetails.item

        if (filter.consumablesOnly && !item.isConsumable) {
            return false
        }

        if (filter.categoryIds.isNotEmpty()) {
            val categoryId = item.categoryId ?: return false
            if (categoryId !in filter.categoryIds) return false
        }

        val pathPrefix = filter.locationPathPrefix?.takeIf { it.isNotBlank() }
        if (pathPrefix != null) {
            val matchesLocation = itemWithDetails.locationPathIds == pathPrefix ||
                itemWithDetails.locationPathIds.startsWith("$pathPrefix/")
            if (!matchesLocation) return false
        }

        if (filter.stockStatus != StockStatus.ALL) {
            val stockState = evaluateStock(item)
            val matchesStock = when (filter.stockStatus) {
                StockStatus.ALL -> true
                StockStatus.NEED_RESTOCK ->
                    stockState == StockState.OUT_OF_STOCK || stockState == StockState.LOW_STOCK
                StockStatus.OUT_OF_STOCK -> stockState == StockState.OUT_OF_STOCK
                StockStatus.LOW_STOCK -> stockState == StockState.LOW_STOCK
                StockStatus.IN_STOCK -> stockState == StockState.IN_STOCK
            }
            if (!matchesStock) return false
        }

        if (filter.expiryStatus != ExpiryStatus.ALL) {
            val evaluation = evaluateExpiry(item.expiryDate, todayUtcMidnightEpochMs)
            val matchesExpiry = when (filter.expiryStatus) {
                ExpiryStatus.ALL -> true
                ExpiryStatus.EXPIRED -> evaluation.state == ExpiryState.EXPIRED
                ExpiryStatus.EXPIRING_7_DAYS -> {
                    val days = evaluation.daysRemaining
                    days != null && days in 0L..EXPIRING_URGENT_DAYS
                }
                ExpiryStatus.EXPIRING_30_DAYS -> {
                    val days = evaluation.daysRemaining
                    days != null && days in 0L..EXPIRING_SOON_DAYS
                }
                ExpiryStatus.NO_EXPIRY -> evaluation.state == ExpiryState.NONE
            }
            if (!matchesExpiry) return false
        }

        return true
    }

    fun sortItems(
        items: List<ItemWithDetails>,
        sort: ItemSort
    ): List<ItemWithDetails> {
        return when (sort) {
            ItemSort.RECENTLY_UPDATED -> items.sortedWith(
                compareByDescending<ItemWithDetails> { it.item.updatedAt }
                    .thenBy { it.item.name.lowercase() }
            )
            ItemSort.NAME_ASC -> items.sortedWith(
                compareBy<ItemWithDetails> { it.item.name.lowercase() }
                    .thenByDescending { it.item.updatedAt }
            )
            ItemSort.EXPIRY_SOONEST -> items.sortedWith(
                compareBy<ItemWithDetails>(
                    { it.item.expiryDate == null },
                    { it.item.expiryDate ?: Long.MAX_VALUE },
                    { it.item.name.lowercase() }
                )
            )
            ItemSort.QUANTITY_LOW_HIGH -> items.sortedWith(
                compareBy<ItemWithDetails>(
                    { !it.item.isConsumable },
                    { it.item.quantity },
                    { it.item.name.lowercase() }
                )
            )
        }
    }
}
