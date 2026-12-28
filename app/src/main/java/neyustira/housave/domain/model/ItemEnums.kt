package neyustira.housave.domain.model

enum class StockStatus {
    ALL,
    IN_STOCK,
    LOW_STOCK,
    OUT_OF_STOCK
}

enum class ExpiryStatus {
    ALL,
    EXPIRING_SOON,
    EXPIRED,
    NO_EXPIRY
}

enum class ItemSort {
    UPDATED_DESC,
    NAME_ASC,
    NAME_DESC,
    EXPIRY_ASC,
    QUANTITY_ASC
}

data class ItemFilter(
    val categoryId: String? = null,
    val locationPathPrefix: String? = null,
    val stockStatus: StockStatus = StockStatus.ALL,
    val expiryStatus: ExpiryStatus = ExpiryStatus.ALL,
    val consumablesOnly: Boolean = false,
    val sort: ItemSort = ItemSort.UPDATED_DESC
)
