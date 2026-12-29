package neyustira.housave.feature.item

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import neyustira.housave.R
import neyustira.housave.core.common.DateFormatter
import neyustira.housave.core.designsystem.component.CollapsibleAccordionCard
import neyustira.housave.core.designsystem.component.HousaveEmptyState
import neyustira.housave.core.designsystem.component.HousaveErrorState
import neyustira.housave.core.designsystem.component.HousaveLoadingState
import neyustira.housave.core.designsystem.component.HousavePrimaryButton
import neyustira.housave.core.designsystem.component.HousaveSegmentedControl
import neyustira.housave.core.designsystem.component.HousaveTextField
import neyustira.housave.core.designsystem.component.HousaveTopAppBar
import neyustira.housave.core.designsystem.component.LocationAccentBlock
import neyustira.housave.core.designsystem.component.LocationIconMapper
import neyustira.housave.core.designsystem.component.QuantityStepper
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.Category
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.model.PhotoType
import neyustira.housave.feature.location.component.LocationPickerBottomSheet
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditItemScreen(
    viewModel: AddEditItemViewModel,
    onNavigateBack: () -> Unit,
    onItemSaved: (itemId: String, itemName: String, isEditing: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onScanQrClick: (() -> Unit)? = null,
    scannedLocationId: String? = null,
    onScannedLocationConsumed: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val scanQrPendingMessage = stringResource(R.string.item_form_scan_qr_pending)
    val cameraPermissionDeniedMessage = stringResource(R.string.item_form_camera_permission_denied)
    val cameraUnavailableMessage = stringResource(R.string.item_form_camera_unavailable)

    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCaptureTypeName by rememberSaveable { mutableStateOf(PhotoType.ITEM.name) }
    var pendingSavedId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSavedName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSavedIsEditing by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val id = pendingSavedId
        val name = pendingSavedName
        val isEditing = pendingSavedIsEditing
        pendingSavedId = null
        pendingSavedName = null
        if (id != null && name != null) {
            onItemSaved(id, name, isEditing)
        }
    }

    LaunchedEffect(scannedLocationId) {
        if (!scannedLocationId.isNullOrBlank()) {
            viewModel.onAction(AddEditItemAction.LocationSelectedById(scannedLocationId))
            onScannedLocationConsumed()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val photoType = runCatching { PhotoType.valueOf(pendingCaptureTypeName) }
                .getOrDefault(PhotoType.ITEM)
            viewModel.onAction(AddEditItemAction.PhotoPicked(uri, photoType))
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val filePath = pendingCameraPath
        val photoType = runCatching { PhotoType.valueOf(pendingCaptureTypeName) }
            .getOrDefault(PhotoType.ITEM)
        pendingCameraPath = null
        if (success && filePath != null) {
            viewModel.onAction(AddEditItemAction.CameraPhotoCaptured(filePath, photoType))
        } else {
            viewModel.onAction(AddEditItemAction.CameraPhotoCancelled(filePath))
        }
    }

    fun launchCamera(photoType: PhotoType) {
        try {
            pendingCaptureTypeName = photoType.name
            val target = viewModel.createCameraCaptureTarget()
            pendingCameraPath = target.file.absolutePath
            cameraLauncher.launch(target.contentUri)
        } catch (_: Throwable) {
            pendingCameraPath = null
            coroutineScope.launch { snackbarHostState.showSnackbar(cameraUnavailableMessage) }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val photoType = runCatching { PhotoType.valueOf(pendingCaptureTypeName) }
                .getOrDefault(PhotoType.ITEM)
            launchCamera(photoType)
        } else {
            coroutineScope.launch { snackbarHostState.showSnackbar(cameraPermissionDeniedMessage) }
        }
    }

    BackHandler(enabled = !uiState.isSaving) {
        viewModel.onAction(AddEditItemAction.Exit)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AddEditItemUiEvent.ItemSaved -> {
                    val shouldAskNotifications = uiState.expiryDate != null &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    if (shouldAskNotifications) {
                        pendingSavedId = event.itemId
                        pendingSavedName = event.itemName
                        pendingSavedIsEditing = event.isEditing
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onItemSaved(event.itemId, event.itemName, event.isEditing)
                    }
                }
                AddEditItemUiEvent.NavigateBack -> onNavigateBack()
            }
        }
    }

    AddEditItemScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        resolvePhotoFile = viewModel::resolvePhotoFile,
        onAction = viewModel::onAction,
        onBackClick = { viewModel.onAction(AddEditItemAction.Exit) },
        modifier = modifier
    )

    if (uiState.isPhotoSourceSheetVisible) {
        PhotoSourceBottomSheet(
            selectedType = uiState.pendingPhotoType,
            onTypeSelected = { viewModel.onAction(AddEditItemAction.SelectPendingPhotoType(it)) },
            onDismissRequest = { viewModel.onAction(AddEditItemAction.DismissPhotoSourceSheet) },
            onCameraClick = {
                val photoType = uiState.pendingPhotoType
                pendingCaptureTypeName = photoType.name
                viewModel.onAction(AddEditItemAction.DismissPhotoSourceSheet)
                val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPermission) {
                    launchCamera(photoType)
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onGalleryClick = {
                val photoType = uiState.pendingPhotoType
                pendingCaptureTypeName = photoType.name
                viewModel.onAction(AddEditItemAction.DismissPhotoSourceSheet)
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    }

    if (uiState.isLocationPickerVisible) {
        LocationPickerBottomSheet(
            title = stringResource(R.string.location_picker_title),
            initialParentId = uiState.selectedLocation?.parentId,
            onDismissRequest = { viewModel.onAction(AddEditItemAction.DismissLocationPicker) },
            onLocationSelected = { selected ->
                if (selected != null) {
                    viewModel.onAction(AddEditItemAction.LocationSelected(selected))
                }
            },
            onScanQrClick = {
                if (onScanQrClick != null) {
                    viewModel.onAction(AddEditItemAction.DismissLocationPicker)
                    onScanQrClick()
                } else {
                    coroutineScope.launch { snackbarHostState.showSnackbar(scanQrPendingMessage) }
                }
            }
        )
    }

    val activeDatePicker = uiState.activeDatePicker
    if (activeDatePicker != null) {
        val initialMillis = when (activeDatePicker) {
            ItemDatePickerTarget.PURCHASE -> uiState.purchaseDate
            ItemDatePickerTarget.EXPIRY -> uiState.expiryDate
        } ?: DateFormatter.todayUtcMidnightEpochMs()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

        DatePickerDialog(
            onDismissRequest = { viewModel.onAction(AddEditItemAction.DismissDatePicker) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onAction(
                            AddEditItemAction.DateSelected(
                                target = activeDatePicker,
                                epochMs = datePickerState.selectedDateMillis
                            )
                        )
                    }
                ) {
                    Text(stringResource(R.string.item_form_date_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.onAction(AddEditItemAction.DismissDatePicker) }
                ) {
                    Text(stringResource(R.string.item_form_date_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditItemScreenContent(
    uiState: AddEditItemUiState,
    snackbarHostState: SnackbarHostState,
    resolvePhotoFile: (String?) -> File?,
    onAction: (AddEditItemAction) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = HousaveTheme.semanticColors

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            HousaveTopAppBar(
                title = stringResource(
                    if (uiState.isEditing) R.string.item_edit_title else R.string.item_add_title
                ),
                onBackClick = onBackClick
            )
        },
        bottomBar = {
            if (!uiState.isLoading && !uiState.isNotFound && !uiState.hasLoadError) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = HousaveDimens.BorderWidth,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(
                                horizontal = HousaveDimens.ScreenHorizontalPadding,
                                vertical = HousaveDimens.Space12
                            )
                    ) {
                        HousavePrimaryButton(
                            text = stringResource(
                                if (uiState.isEditing) {
                                    R.string.item_form_save_edit
                                } else {
                                    R.string.item_form_save_create
                                }
                            ),
                            onClick = { onAction(AddEditItemAction.Save) },
                            enabled = !uiState.isProcessingPhoto,
                            isLoading = uiState.isSaving
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isLoading -> {
                    HousaveLoadingState(
                        message = stringResource(R.string.item_form_loading),
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                uiState.hasLoadError -> {
                    HousaveErrorState(
                        title = stringResource(R.string.item_form_error_title),
                        description = stringResource(R.string.item_form_error_desc),
                        retryLabel = stringResource(R.string.location_picker_retry),
                        onRetry = { onAction(AddEditItemAction.RetryLoad) },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                uiState.isNotFound -> {
                    HousaveEmptyState(
                        icon = Icons.Outlined.Inventory2,
                        title = stringResource(R.string.item_form_not_found_title),
                        description = stringResource(R.string.item_form_not_found_desc),
                        actionLabel = stringResource(R.string.item_detail_go_back),
                        onAction = onBackClick,
                        illustrationRes = R.drawable.ill_empty_search,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                horizontal = HousaveDimens.ScreenHorizontalPadding,
                                vertical = HousaveDimens.Space16
                            ),
                        verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space16)
                    ) {
                        // Photos strip
                        ItemPhotosSection(
                            photos = uiState.photos,
                            isProcessingPhoto = uiState.isProcessingPhoto,
                            hasPhotoError = uiState.photoError,
                            isSaving = uiState.isSaving,
                            resolvePhotoFile = resolvePhotoFile,
                            onAddPhotoClick = { onAction(AddEditItemAction.OpenPhotoSourceSheet) },
                            onToggleType = { onAction(AddEditItemAction.TogglePhotoType(it)) },
                            onSetPrimary = { onAction(AddEditItemAction.SetPrimaryPhoto(it)) },
                            onRemovePhoto = { onAction(AddEditItemAction.RemovePhoto(it)) }
                        )

                        // Required: Item Name
                        HousaveTextField(
                            value = uiState.name,
                            onValueChange = { onAction(AddEditItemAction.NameChanged(it)) },
                            label = stringResource(R.string.item_form_name_label),
                            placeholder = stringResource(R.string.item_form_name_placeholder),
                            errorText = uiState.nameError?.let { itemFormErrorText(it) },
                            enabled = !uiState.isSaving
                        )

                        // Required: Location Selector
                        LocationSelectorField(
                            selectedLocation = uiState.selectedLocation,
                            errorText = uiState.locationError?.let { itemFormErrorText(it) },
                            enabled = !uiState.isSaving,
                            onClick = { onAction(AddEditItemAction.OpenLocationPicker) }
                        )

                        // Optional Collapsible Accordion: Additional
                        CollapsibleAccordionCard(
                            title = stringResource(R.string.item_form_additional_title),
                            leadingIcon = Icons.Rounded.Tune,
                            expanded = uiState.isAdditionalExpanded,
                            onToggleExpand = { onAction(AddEditItemAction.ToggleAdditionalExpanded) }
                        ) {
                            // Consumable switch
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = HousaveDimens.MinTouchTarget),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.item_form_consumable_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.item_form_consumable_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(HousaveDimens.Space12))
                                Switch(
                                    checked = uiState.isConsumable,
                                    onCheckedChange = {
                                        onAction(AddEditItemAction.ConsumableChanged(it))
                                    },
                                    enabled = !uiState.isSaving,
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }

                            HorizontalDivider(
                                thickness = HousaveDimens.BorderWidth,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )

                            // Quantity stepper
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.item_form_qty_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                QuantityStepper(
                                    quantity = uiState.quantity,
                                    unit = uiState.unit.takeIf { it.isNotBlank() },
                                    onQuantityChange = {
                                        onAction(AddEditItemAction.QuantityChanged(it))
                                    },
                                    enabled = !uiState.isSaving
                                )
                            }

                            // Min Qty (shown when consumable) + Unit
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
                            ) {
                                if (uiState.isConsumable) {
                                    HousaveTextField(
                                        value = uiState.minQuantityText,
                                        onValueChange = {
                                            onAction(AddEditItemAction.MinQuantityChanged(it))
                                        },
                                        label = stringResource(R.string.item_form_min_qty_label),
                                        placeholder = stringResource(R.string.item_form_min_qty_placeholder),
                                        errorText = uiState.minQuantityError?.let {
                                            itemFormErrorText(it)
                                        },
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Number
                                        ),
                                        enabled = !uiState.isSaving,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                HousaveTextField(
                                    value = uiState.unit,
                                    onValueChange = { onAction(AddEditItemAction.UnitChanged(it)) },
                                    label = stringResource(R.string.item_form_unit_label),
                                    placeholder = stringResource(R.string.item_form_unit_placeholder),
                                    enabled = !uiState.isSaving,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Category selector chips
                            Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space6)) {
                                Text(
                                    text = stringResource(R.string.item_form_category_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (uiState.categories.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.item_form_category_empty),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8),
                                        verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
                                    ) {
                                        uiState.categories.forEach { category ->
                                            val isSelected = category.id == uiState.selectedCategoryId
                                            CategoryChip(
                                                category = category,
                                                selected = isSelected,
                                                enabled = !uiState.isSaving,
                                                onClick = {
                                                    onAction(
                                                        AddEditItemAction.CategoryToggled(category.id)
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Purchase Date
                            DateSelectorField(
                                label = stringResource(R.string.item_form_purchase_date_label),
                                epochMs = uiState.purchaseDate,
                                enabled = !uiState.isSaving,
                                onOpenPicker = {
                                    onAction(
                                        AddEditItemAction.OpenDatePicker(
                                            ItemDatePickerTarget.PURCHASE
                                        )
                                    )
                                },
                                onClear = {
                                    onAction(
                                        AddEditItemAction.ClearDate(
                                            ItemDatePickerTarget.PURCHASE
                                        )
                                    )
                                }
                            )

                            // Expiry Date
                            DateSelectorField(
                                label = stringResource(R.string.item_form_expiry_date_label),
                                epochMs = uiState.expiryDate,
                                helperText = if (uiState.expiryDate != null) {
                                    stringResource(R.string.item_form_expiry_note)
                                } else {
                                    null
                                },
                                enabled = !uiState.isSaving,
                                onOpenPicker = {
                                    onAction(
                                        AddEditItemAction.OpenDatePicker(
                                            ItemDatePickerTarget.EXPIRY
                                        )
                                    )
                                },
                                onClear = {
                                    onAction(
                                        AddEditItemAction.ClearDate(
                                            ItemDatePickerTarget.EXPIRY
                                        )
                                    )
                                }
                            )

                            // Notes / Detail
                            HousaveTextField(
                                value = uiState.notes,
                                onValueChange = { onAction(AddEditItemAction.NotesChanged(it)) },
                                label = stringResource(R.string.item_form_notes_label),
                                placeholder = stringResource(R.string.item_form_notes_placeholder),
                                singleLine = false,
                                minLines = 2,
                                maxLines = 4,
                                enabled = !uiState.isSaving
                            )
                        }

                        if (uiState.formError != null) {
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
                                        text = itemFormErrorText(uiState.formError),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semanticColors.onDangerContainer
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(HousaveDimens.Space8))
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemPhotosSection(
    photos: List<DraftItemPhoto>,
    isProcessingPhoto: Boolean,
    hasPhotoError: Boolean,
    isSaving: Boolean,
    resolvePhotoFile: (String?) -> File?,
    onAddPhotoClick: () -> Unit,
    onToggleType: (String) -> Unit,
    onSetPrimary: (String) -> Unit,
    onRemovePhoto: (String) -> Unit
) {
    val semanticColors = HousaveTheme.semanticColors

    Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)) {
        Text(
            text = stringResource(R.string.item_form_photos_label),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space10),
            contentPadding = PaddingValues(vertical = HousaveDimens.Space2)
        ) {
            item(key = "add_photo_card") {
                Surface(
                    onClick = onAddPhotoClick,
                    enabled = !isSaving && !isProcessingPhoto,
                    shape = RoundedCornerShape(HousaveRadius.Card),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = HousaveDimens.BorderWidth,
                        color = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.size(width = 104.dp, height = 128.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(HousaveDimens.Space8)
                    ) {
                        if (isProcessingPhoto) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(HousaveDimens.Space24),
                                strokeWidth = HousaveDimens.Space2,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(HousaveDimens.Space8))
                            Text(
                                text = stringResource(R.string.item_form_photo_processing),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(HousaveDimens.SheetActionIconBoxSize)
                                    .clip(RoundedCornerShape(HousaveRadius.Input))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(HousaveDimens.Space20)
                                )
                            }
                            Spacer(modifier = Modifier.height(HousaveDimens.Space8))
                            Text(
                                text = stringResource(R.string.item_form_photo_add),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            items(
                items = photos,
                key = { it.draftId }
            ) { photo ->
                DraftPhotoCard(
                    photo = photo,
                    file = resolvePhotoFile(photo.filePath),
                    enabled = !isSaving,
                    onToggleType = { onToggleType(photo.draftId) },
                    onSetPrimary = { onSetPrimary(photo.draftId) },
                    onRemove = { onRemovePhoto(photo.draftId) }
                )
            }
        }

        Text(
            text = stringResource(R.string.item_form_photos_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (hasPhotoError) {
            Text(
                text = stringResource(R.string.item_form_photo_error),
                style = MaterialTheme.typography.bodySmall,
                color = semanticColors.onDangerContainer
            )
        }
    }
}

@Composable
private fun DraftPhotoCard(
    photo: DraftItemPhoto,
    file: File?,
    enabled: Boolean,
    onToggleType: () -> Unit,
    onSetPrimary: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (photo.isPrimary) 1.5.dp else HousaveDimens.BorderWidth,
            color = if (photo.isPrimary) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier.width(116.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (file != null) {
                    AsyncImage(
                        model = file,
                        contentDescription = stringResource(R.string.cd_item_form_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(HousaveDimens.Space24)
                            .align(Alignment.Center)
                    )
                }

                // Remove button with dark scrim for readable contrast over any photo
                IconButton(
                    onClick = onRemove,
                    enabled = enabled,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(HousaveDimens.MinTouchTarget)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_item_form_remove_photo),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = HousaveDimens.MinTouchTarget),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = HousaveDimens.MinTouchTarget)
                        .clickable(
                            enabled = enabled,
                            onClickLabel = stringResource(R.string.cd_item_form_toggle_type),
                            onClick = onToggleType
                        )
                        .padding(horizontal = HousaveDimens.Space6),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(
                            if (photo.photoType == PhotoType.ITEM) {
                                R.string.item_form_photo_type_item
                            } else {
                                R.string.item_form_photo_type_context
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onSetPrimary,
                    enabled = enabled && !photo.isPrimary,
                    modifier = Modifier.size(HousaveDimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = if (photo.isPrimary) {
                            Icons.Rounded.Star
                        } else {
                            Icons.Outlined.StarOutline
                        },
                        contentDescription = stringResource(
                            if (photo.isPrimary) {
                                R.string.item_form_photo_primary
                            } else {
                                R.string.cd_item_form_set_primary
                            }
                        ),
                        tint = if (photo.isPrimary) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(HousaveDimens.Space16)
                    )
                }
            }
        }
    }
}

@Composable
private fun LocationSelectorField(
    selectedLocation: Location?,
    errorText: String?,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val semanticColors = HousaveTheme.semanticColors
    val borderColor = if (errorText != null) {
        semanticColors.danger
    } else {
        MaterialTheme.colorScheme.outline
    }

    Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space6)) {
        Text(
            text = stringResource(R.string.item_form_location_label),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(HousaveRadius.Input),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(HousaveDimens.BorderWidth, borderColor),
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
                if (selectedLocation != null) {
                    Box(modifier = Modifier.weight(1f)) {
                        LocationAccentBlock(
                            pathText = selectedLocation.fullPathName,
                            accentColor = LocationIconMapper.parseColor(
                                colorHex = selectedLocation.colorHex,
                                fallback = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                    Spacer(modifier = Modifier.width(HousaveDimens.Space8))
                    Text(
                        text = stringResource(R.string.item_form_location_change),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(HousaveDimens.Space20)
                    )
                    Spacer(modifier = Modifier.width(HousaveDimens.Space8))
                    Text(
                        text = stringResource(R.string.item_form_location_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = if (selectedLocation != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(HousaveDimens.Space20)
                )
            }
        }

        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = semanticColors.onDangerContainer
            )
        }
    }
}

@Composable
private fun CategoryChip(
    category: Category,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(HousaveRadius.Input),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = HousaveDimens.BorderWidth,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier
            .heightIn(min = HousaveDimens.MinTouchTarget)
            .semantics { this.selected = selected }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = HousaveDimens.Space12)
        ) {
            Text(
                text = category.name,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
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

@Composable
private fun DateSelectorField(
    label: String,
    epochMs: Long?,
    enabled: Boolean,
    onOpenPicker: () -> Unit,
    onClear: () -> Unit,
    helperText: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space6)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Surface(
            onClick = onOpenPicker,
            enabled = enabled,
            shape = RoundedCornerShape(HousaveRadius.Input),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = HousaveDimens.BorderWidth,
                color = MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = HousaveDimens.MinTouchTarget)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = HousaveDimens.Space12, end = HousaveDimens.Space4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = null,
                    tint = if (epochMs != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(HousaveDimens.Space16)
                )
                Spacer(modifier = Modifier.width(HousaveDimens.Space10))
                Text(
                    text = if (epochMs != null) {
                        DateFormatter.formatDateUtc(epochMs)
                    } else {
                        stringResource(R.string.item_form_date_placeholder)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (epochMs != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f)
                )
                if (epochMs != null) {
                    IconButton(
                        onClick = onClear,
                        enabled = enabled,
                        modifier = Modifier.size(HousaveDimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_item_form_clear_date),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(HousaveDimens.Space16)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(HousaveDimens.Space12))
                }
            }
        }
        if (!helperText.isNullOrBlank()) {
            Text(
                text = helperText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoSourceBottomSheet(
    selectedType: PhotoType,
    onTypeSelected: (PhotoType) -> Unit,
    onDismissRequest: () -> Unit,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(
            topStart = HousaveRadius.SegmentedTrack,
            topEnd = HousaveRadius.SegmentedTrack
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
                .padding(bottom = HousaveDimens.Space24),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
        ) {
            Text(
                text = stringResource(R.string.item_form_photo_sheet_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space6)) {
                Text(
                    text = stringResource(R.string.item_form_photo_sheet_type_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HousaveSegmentedControl(
                    options = listOf(
                        stringResource(R.string.item_form_photo_type_item),
                        stringResource(R.string.item_form_photo_type_context)
                    ),
                    selectedIndex = if (selectedType == PhotoType.ITEM) 0 else 1,
                    onOptionSelected = { index ->
                        onTypeSelected(if (index == 0) PhotoType.ITEM else PhotoType.CONTEXT)
                    }
                )
                Text(
                    text = stringResource(
                        if (selectedType == PhotoType.ITEM) {
                            R.string.item_form_photo_sheet_item_desc
                        } else {
                            R.string.item_form_photo_sheet_context_desc
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PhotoActionRow(
                icon = Icons.Outlined.CameraAlt,
                title = stringResource(R.string.item_form_photo_camera),
                onClick = onCameraClick
            )
            PhotoActionRow(
                icon = Icons.Outlined.PhotoLibrary,
                title = stringResource(R.string.item_form_photo_gallery),
                onClick = onGalleryClick
            )
        }
    }
}

@Composable
private fun PhotoActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(HousaveRadius.Input),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = HousaveDimens.MinTouchTarget)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = HousaveDimens.Space14, vertical = HousaveDimens.Space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(HousaveDimens.AccordionIconBoxSize)
                    .clip(RoundedCornerShape(HousaveRadius.SmallControl))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(HousaveDimens.Space16)
                )
            }
            Spacer(modifier = Modifier.width(HousaveDimens.Space12))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun itemFormErrorText(error: ItemFormError): String = when (error) {
    ItemFormError.BLANK_NAME -> stringResource(R.string.item_form_error_blank_name)
    ItemFormError.LOCATION_REQUIRED -> stringResource(R.string.item_form_error_location_required)
    ItemFormError.INVALID_QUANTITY -> stringResource(R.string.item_form_error_invalid_quantity)
    ItemFormError.PHOTO_FAILED -> stringResource(R.string.item_form_photo_error)
    ItemFormError.SAVE_FAILED -> stringResource(R.string.item_form_error_save_generic)
}

@Preview(showBackground = true)
@Composable
private fun AddEditItemScreenContentPreview() {
    val location = Location(
        id = "loc-1",
        name = "Top Drawer",
        locationType = LocationType.CONTAINER,
        depth = 2,
        pathIds = "/r/d/loc-1",
        fullPathName = "Bedroom > Work Desk > Top Drawer",
        colorHex = "#4E342E",
        createdAt = 0L,
        updatedAt = 0L
    )
    val categories = listOf(
        Category(id = "c1", name = "Documents", createdAt = 0L, updatedAt = 0L),
        Category(id = "c2", name = "Electronics", createdAt = 0L, updatedAt = 0L),
        Category(id = "c3", name = "Medicine & First Aid", createdAt = 0L, updatedAt = 0L)
    )
    HousaveTheme {
        AddEditItemScreenContent(
            uiState = AddEditItemUiState(
                isLoading = false,
                isEditing = false,
                name = "Passport",
                selectedLocation = location,
                categories = categories,
                selectedCategoryId = "c1",
                isAdditionalExpanded = true,
                isConsumable = true,
                quantity = 2,
                minQuantityText = "1",
                unit = "pcs"
            ),
            snackbarHostState = remember { SnackbarHostState() },
            resolvePhotoFile = { null },
            onAction = {},
            onBackClick = {}
        )
    }
}
