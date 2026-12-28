package neyustira.housave.feature.location.component

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import neyustira.housave.R
import neyustira.housave.core.designsystem.component.HousaveCompactOutlinedButton
import neyustira.housave.core.designsystem.component.HousavePrimaryButton
import neyustira.housave.core.designsystem.component.HousaveTextField
import neyustira.housave.core.designsystem.component.LocationAccentBlock
import neyustira.housave.core.designsystem.component.LocationIconMapper
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType
import java.io.File

/**
 * Reusable modal bottom sheet for creating or editing a Location.
 * Opens an inline parent-location picker so callers (`LocationPickerBottomSheet` and
 * `LocationDetailScreen`) never hit nested ViewModel collisions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditLocationModal(
    state: AddEditLocationState,
    allLocations: List<Location>,
    resolvePhotoFile: (String?) -> File?,
    onAction: (AddEditLocationAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAction(AddEditLocationAction.PhotoPicked(uri))
        }
    }

    ModalBottomSheet(
        onDismissRequest = { onAction(AddEditLocationAction.Dismiss) },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(
            topStart = HousaveRadius.SegmentedTrack,
            topEnd = HousaveRadius.SegmentedTrack
        ),
        modifier = modifier
    ) {
        AddEditLocationModalContent(
            state = state,
            resolvePhotoFile = resolvePhotoFile,
            onAction = onAction,
            onPickPhotoClick = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    }

    if (state.isParentPickerVisible) {
        val parentSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { onAction(AddEditLocationAction.DismissParentPicker) },
            sheetState = parentSheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(
                topStart = HousaveRadius.SegmentedTrack,
                topEnd = HousaveRadius.SegmentedTrack
            )
        ) {
            LocationPickerSheetContent(
                title = stringResource(R.string.location_picker_parent_title),
                allLocations = allLocations,
                isLoading = false,
                hasError = false,
                allowRootSelection = true,
                excludeSubtreePath = state.editingSourcePathIds,
                initialParentId = state.parentId,
                onRetry = {},
                onLocationSelected = { selectedParent ->
                    onAction(AddEditLocationAction.ParentSelected(selectedParent))
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditLocationModalContent(
    state: AddEditLocationState,
    resolvePhotoFile: (String?) -> File?,
    onAction: (AddEditLocationAction) -> Unit,
    onPickPhotoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = HousaveTheme.semanticColors
    val accentColor = LocationIconMapper.parseColor(
        colorHex = state.colorHex,
        fallback = MaterialTheme.colorScheme.primary
    )
    val selectedPhotoFile = resolvePhotoFile(state.photoPath)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
            .padding(bottom = HousaveDimens.Space24),
        verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space16)
    ) {
        Text(
            text = stringResource(
                if (state.isEditing) {
                    R.string.location_modal_edit_title
                } else {
                    R.string.location_modal_add_title
                }
            ),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        HousaveTextField(
            value = state.name,
            onValueChange = { onAction(AddEditLocationAction.NameChanged(it)) },
            label = stringResource(R.string.location_modal_name_label),
            placeholder = stringResource(R.string.location_modal_name_placeholder),
            errorText = state.nameError?.let { errorTextFor(it) },
            enabled = !state.isSaving
        )

        // Parent location selector
        Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space6)) {
            Text(
                text = stringResource(R.string.location_modal_parent_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                onClick = { onAction(AddEditLocationAction.OpenParentPicker) },
                enabled = !state.isSaving,
                shape = RoundedCornerShape(HousaveRadius.Input),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    HousaveDimens.BorderWidth,
                    MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = HousaveDimens.MinTouchTarget)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = HousaveDimens.Space12,
                            vertical = HousaveDimens.Space12
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        LocationAccentBlock(
                            pathText = state.parentDisplayPath
                                ?: stringResource(R.string.location_modal_parent_root),
                            accentColor = accentColor
                        )
                    }
                    Spacer(modifier = Modifier.width(HousaveDimens.Space8))
                    Text(
                        text = stringResource(R.string.location_modal_parent_change),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(HousaveDimens.Space20)
                    )
                }
            }
        }

        // Location type chips
        Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space6)) {
            Text(
                text = stringResource(R.string.location_modal_type_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8),
                verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
            ) {
                LocationType.entries.forEach { type ->
                    val isSelected = type == state.locationType
                    Surface(
                        onClick = { onAction(AddEditLocationAction.TypeChanged(type)) },
                        enabled = !state.isSaving,
                        shape = RoundedCornerShape(HousaveRadius.Input),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            HousaveDimens.BorderWidth,
                            if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        ),
                        modifier = Modifier
                            .heightIn(min = HousaveDimens.MinTouchTarget)
                            .semantics { selected = isSelected }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = HousaveDimens.Space12),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = LocationIconMapper.locationTypeIcon(type),
                                contentDescription = null,
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(HousaveDimens.Space16)
                            )
                            Spacer(modifier = Modifier.width(HousaveDimens.Space6))
                            Text(
                                text = locationTypeLabel(type),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Icon picker
        Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space6)) {
            Text(
                text = stringResource(R.string.location_modal_icon_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)) {
                items(
                    items = LocationIconMapper.PICKER_OPTIONS,
                    key = { it.key }
                ) { option ->
                    val isSelected = option.key == state.iconKey
                    Surface(
                        onClick = { onAction(AddEditLocationAction.IconSelected(option.key)) },
                        enabled = !state.isSaving,
                        shape = RoundedCornerShape(HousaveRadius.Input),
                        color = if (isSelected) {
                            accentColor.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            HousaveDimens.BorderWidth,
                            if (isSelected) accentColor else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .size(HousaveDimens.MinTouchTarget)
                            .semantics {
                                selected = isSelected
                                contentDescription = option.label
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = null,
                                tint = if (isSelected) {
                                    accentColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(HousaveDimens.Space20)
                            )
                        }
                    }
                }
            }
        }

        // Color swatch picker
        Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space6)) {
            Text(
                text = stringResource(R.string.location_modal_color_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)) {
                items(
                    items = LocationIconMapper.COLOR_SWATCHES,
                    key = { it }
                ) { swatchHex ->
                    val isSelected = swatchHex.equals(state.colorHex, ignoreCase = true)
                    val swatchColor = LocationIconMapper.parseColor(swatchHex)
                    val swatchDescription = stringResource(
                        R.string.cd_location_color_option,
                        swatchHex
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(HousaveDimens.MinTouchTarget)
                            .clip(CircleShape)
                            .border(
                                width = if (isSelected) 2.dp else 0.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    Color.Transparent
                                },
                                shape = CircleShape
                            )
                            .padding(HousaveDimens.Space4)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .clickable(enabled = !state.isSaving) {
                                onAction(AddEditLocationAction.ColorSelected(swatchHex))
                            }
                            .semantics {
                                selected = isSelected
                                contentDescription = swatchDescription
                            }
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.cd_selected_color),
                                tint = Color.White,
                                modifier = Modifier.size(HousaveDimens.Space20)
                            )
                        }
                    }
                }
            }
        }

        // Optional cover photo
        Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)) {
            Text(
                text = stringResource(R.string.location_modal_photo_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
            ) {
                if (state.isProcessingPhoto) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(HousaveRadius.Input))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(HousaveDimens.Space24),
                            strokeWidth = HousaveDimens.Space2,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = stringResource(R.string.location_modal_photo_processing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (selectedPhotoFile != null) {
                    AsyncImage(
                        model = selectedPhotoFile,
                        contentDescription = stringResource(R.string.cd_location_cover_preview),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(HousaveRadius.Input))
                            .border(
                                HousaveDimens.BorderWidth,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(HousaveRadius.Input)
                            )
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space4)) {
                        HousaveCompactOutlinedButton(
                            text = stringResource(R.string.location_modal_photo_change),
                            onClick = onPickPhotoClick,
                            enabled = !state.isSaving,
                            leadingIcon = Icons.Outlined.AddPhotoAlternate
                        )
                        HousaveCompactOutlinedButton(
                            text = stringResource(R.string.location_modal_photo_remove),
                            onClick = { onAction(AddEditLocationAction.RemovePhoto) },
                            enabled = !state.isSaving,
                            leadingIcon = Icons.Outlined.DeleteOutline
                        )
                    }
                } else {
                    HousaveCompactOutlinedButton(
                        text = stringResource(R.string.location_modal_photo_add),
                        onClick = onPickPhotoClick,
                        enabled = !state.isSaving,
                        leadingIcon = Icons.Outlined.AddPhotoAlternate
                    )
                }
            }
        }

        HousaveTextField(
            value = state.notes,
            onValueChange = { onAction(AddEditLocationAction.NotesChanged(it)) },
            label = stringResource(R.string.location_modal_notes_label),
            placeholder = stringResource(R.string.location_modal_notes_placeholder),
            singleLine = false,
            minLines = 2,
            maxLines = 4,
            enabled = !state.isSaving
        )

        if (state.formError != null) {
            Surface(
                shape = RoundedCornerShape(HousaveRadius.Input),
                color = semanticColors.dangerContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(HousaveDimens.Space12),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = stringResource(R.string.cd_error_icon),
                        tint = semanticColors.onDangerContainer,
                        modifier = Modifier.size(HousaveDimens.Space20)
                    )
                    Spacer(modifier = Modifier.width(HousaveDimens.Space8))
                    Text(
                        text = errorTextFor(state.formError),
                        style = MaterialTheme.typography.bodySmall,
                        color = semanticColors.onDangerContainer
                    )
                }
            }
        }

        HousavePrimaryButton(
            text = stringResource(
                if (state.isEditing) {
                    R.string.location_modal_save_update
                } else {
                    R.string.location_modal_save_create
                }
            ),
            onClick = { onAction(AddEditLocationAction.Save) },
            enabled = !state.isProcessingPhoto,
            isLoading = state.isSaving
        )
    }
}

@Composable
fun locationTypeLabel(type: LocationType): String = when (type) {
    LocationType.ROOM -> stringResource(R.string.location_type_room)
    LocationType.FURNITURE -> stringResource(R.string.location_type_furniture)
    LocationType.CONTAINER -> stringResource(R.string.location_type_container)
    LocationType.SPOT -> stringResource(R.string.location_type_spot)
}

@Composable
private fun errorTextFor(error: LocationFormError): String = when (error) {
    LocationFormError.BLANK_NAME -> stringResource(R.string.location_modal_error_blank_name)
    LocationFormError.CIRCULAR_MOVE -> stringResource(R.string.location_modal_error_circular_move)
    LocationFormError.SAVE_FAILED -> stringResource(R.string.location_modal_error_save_generic)
    LocationFormError.PHOTO_FAILED -> stringResource(R.string.location_modal_photo_error)
}

@Preview(showBackground = true)
@Composable
private fun AddEditLocationModalContentPreview() {
    HousaveTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            AddEditLocationModalContent(
                state = AddEditLocationState(
                    name = "Top Drawer",
                    parentId = "loc-1",
                    parentDisplayPath = "Bedroom > Work Desk",
                    locationType = LocationType.CONTAINER,
                    iconKey = "drawer",
                    colorHex = "#4E342E",
                    notes = "Keys, passport, and USB drives"
                ),
                resolvePhotoFile = { null },
                onAction = {},
                onPickPhotoClick = {}
            )
        }
    }
}
