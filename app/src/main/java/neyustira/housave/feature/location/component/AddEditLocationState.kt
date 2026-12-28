package neyustira.housave.feature.location.component

import android.net.Uri
import neyustira.housave.core.designsystem.component.LocationIconMapper
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationError
import neyustira.housave.domain.model.LocationType

enum class LocationFormError {
    BLANK_NAME,
    CIRCULAR_MOVE,
    SAVE_FAILED,
    PHOTO_FAILED
}

/**
 * Shared immutable form state for creating or editing a location from either
 * `LocationPickerBottomSheet` or `LocationDetailScreen`.
 */
data class AddEditLocationState(
    val editingLocationId: String? = null,
    val editingSourcePathIds: String? = null,
    val name: String = "",
    val parentId: String? = null,
    val parentDisplayPath: String? = null,
    val locationType: LocationType = LocationType.ROOM,
    val iconKey: String = LocationIconMapper.defaultIconKeyForType(LocationType.ROOM),
    val colorHex: String = LocationIconMapper.DEFAULT_COLOR_HEX,
    val photoPath: String? = null,
    val notes: String = "",
    val isProcessingPhoto: Boolean = false,
    val isSaving: Boolean = false,
    val nameError: LocationFormError? = null,
    val formError: LocationFormError? = null,
    val isParentPickerVisible: Boolean = false
) {
    val isEditing: Boolean get() = editingLocationId != null

    companion object {
        fun forCreate(parent: Location?): AddEditLocationState {
            val defaultType = if (parent == null) LocationType.ROOM else LocationType.CONTAINER
            return AddEditLocationState(
                parentId = parent?.id,
                parentDisplayPath = parent?.fullPathName,
                locationType = defaultType,
                iconKey = LocationIconMapper.defaultIconKeyForType(defaultType),
                colorHex = parent?.colorHex ?: LocationIconMapper.DEFAULT_COLOR_HEX
            )
        }

        fun forEdit(source: Location, allLocations: List<Location>): AddEditLocationState {
            val parent = source.parentId?.let { parentId ->
                allLocations.firstOrNull { it.id == parentId }
            }
            return AddEditLocationState(
                editingLocationId = source.id,
                editingSourcePathIds = source.pathIds,
                name = source.name,
                parentId = source.parentId,
                parentDisplayPath = parent?.fullPathName,
                locationType = source.locationType,
                iconKey = source.iconName ?: LocationIconMapper.defaultIconKeyForType(source.locationType),
                colorHex = source.colorHex ?: LocationIconMapper.DEFAULT_COLOR_HEX,
                photoPath = source.photoPath,
                notes = source.notes.orEmpty()
            )
        }
    }
}

sealed interface AddEditLocationAction {
    data class NameChanged(val value: String) : AddEditLocationAction
    data class TypeChanged(val type: LocationType) : AddEditLocationAction
    data class IconSelected(val iconKey: String) : AddEditLocationAction
    data class ColorSelected(val colorHex: String) : AddEditLocationAction
    data class NotesChanged(val value: String) : AddEditLocationAction
    data object OpenParentPicker : AddEditLocationAction
    data object DismissParentPicker : AddEditLocationAction
    data class ParentSelected(val parent: Location?) : AddEditLocationAction
    data class PhotoPicked(val uri: Uri) : AddEditLocationAction
    data object RemovePhoto : AddEditLocationAction
    data object Save : AddEditLocationAction
    data object Dismiss : AddEditLocationAction
}

fun Throwable.toLocationFormError(): LocationFormError = when (this) {
    is LocationError.BlankName -> LocationFormError.BLANK_NAME
    is LocationError.CircularMove -> LocationFormError.CIRCULAR_MOVE
    else -> LocationFormError.SAVE_FAILED
}
