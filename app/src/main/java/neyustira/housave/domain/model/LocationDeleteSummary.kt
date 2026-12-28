package neyustira.housave.domain.model

/**
 * Counts shown in the cascade delete confirmation dialog so the user sees the
 * exact impact before permanently removing a location subtree.
 */
data class LocationDeleteSummary(
    val locationId: String,
    val locationName: String,
    val descendantCount: Int,
    val itemCount: Int
)

/**
 * Result returned after a cascade delete commits successfully.
 */
data class DeleteLocationResult(
    val deletedLocationCount: Int,
    val deletedItemCount: Int,
    val cleanedPhotoCount: Int
)
