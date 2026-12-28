package neyustira.housave.domain.model

/**
 * Domain errors returned by location hierarchy operations so ViewModels can map
 * specific failure reasons (like circular moves) to clear inline UI messages.
 */
sealed class LocationError(override val message: String) : Exception(message) {
    data object BlankName : LocationError("Location name cannot be empty.")
    data object LocationNotFound : LocationError("Location could not be found.")
    data object ParentNotFound : LocationError("Parent location could not be found.")
    data object CircularMove : LocationError(
        "A location cannot be moved inside itself or one of its sub-locations."
    )
}
