package neyustira.housave.domain.model

enum class LocationType {
    ROOM,
    FURNITURE,
    CONTAINER,
    SPOT
}

/**
 * Represents any node in the N-level location hierarchy (room, furniture,
 * container, or specific spot). Canvas fields are reserved for the v2 2D room layout.
 */
data class Location(
    val id: String,
    val parentId: String? = null,
    val name: String,
    val locationType: LocationType = LocationType.SPOT,
    val depth: Int = 0,
    val pathIds: String,
    val fullPathName: String,
    val iconName: String? = null,
    val colorHex: String? = null,
    val photoPath: String? = null,
    val qrCode: String? = null,
    val notes: String? = null,
    val canvasX: Double? = null,
    val canvasY: Double? = null,
    val canvasW: Double? = null,
    val canvasH: Double? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)
