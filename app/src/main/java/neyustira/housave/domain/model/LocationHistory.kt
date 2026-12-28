package neyustira.housave.domain.model

data class LocationHistory(
    val id: String,
    val itemId: String,
    val fromLocationId: String? = null,
    val toLocationId: String? = null,
    val fromLocationSnapshot: String? = null,
    val toLocationSnapshot: String,
    val moveNote: String? = null,
    val movedAt: Long
)
