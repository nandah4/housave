package neyustira.housave.domain.model

enum class StockStatus {
    ALL,
    NEED_RESTOCK,
    OUT_OF_STOCK,
    LOW_STOCK,
    IN_STOCK
}

enum class ExpiryStatus {
    ALL,
    EXPIRED,
    EXPIRING_7_DAYS,
    EXPIRING_30_DAYS,
    NO_EXPIRY
}

enum class ItemSort {
    RECENTLY_UPDATED,
    NAME_ASC,
    EXPIRY_SOONEST,
    QUANTITY_LOW_HIGH
}

data class ItemFilter(
    val categoryIds: Set<String> = emptySet(),
    val locationPathPrefix: String? = null,
    val stockStatus: StockStatus = StockStatus.ALL,
    val expiryStatus: ExpiryStatus = ExpiryStatus.ALL,
    val consumablesOnly: Boolean = false,
    val sort: ItemSort = ItemSort.RECENTLY_UPDATED
) {
    /**
     * Counts explicit narrowing filters shown as removable chips and indicator dots.
     * Sort order alone is excluded because it reorders without hiding items.
     */
    val activeFilterCount: Int
        get() = categoryIds.size +
            (if (!locationPathPrefix.isNullOrBlank()) 1 else 0) +
            (if (stockStatus != StockStatus.ALL) 1 else 0) +
            (if (expiryStatus != ExpiryStatus.ALL) 1 else 0) +
            (if (consumablesOnly) 1 else 0)

    val hasActiveFilters: Boolean
        get() = activeFilterCount > 0

    val hasItemOnlyFilters: Boolean
        get() = hasActiveFilters
}
