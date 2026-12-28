package neyustira.housave.domain.model

/**
 * Domain errors returned by item creation, editing, quick move, and undo operations
 * so ViewModels can map each failure reason to clear inline or snackbar feedback.
 */
sealed class ItemError(override val message: String) : Exception(message) {
    data object BlankName : ItemError("Item name cannot be empty.")
    data object LocationRequired : ItemError("Please choose a location for this item.")
    data object InvalidQuantity : ItemError("Quantity cannot be negative.")
    data object ItemNotFound : ItemError("Item could not be found.")
    data object LocationNotFound : ItemError("Selected location could not be found.")
    data object SameLocation : ItemError("Item is already in that location.")
    data object UndoUnavailable : ItemError("Previous location is no longer available.")
}
