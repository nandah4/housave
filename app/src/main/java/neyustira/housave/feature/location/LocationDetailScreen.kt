package neyustira.housave.feature.location

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import neyustira.housave.R
import neyustira.housave.core.designsystem.component.HousaveEmptyState
import neyustira.housave.core.designsystem.component.HousaveErrorState
import neyustira.housave.core.designsystem.component.HousaveItemCard
import neyustira.housave.core.designsystem.component.HousaveLoadingState
import neyustira.housave.core.designsystem.component.HousaveSegmentedControl
import neyustira.housave.core.designsystem.component.HousaveTopAppBar
import neyustira.housave.core.designsystem.component.LocationIconMapper
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationDeleteSummary
import neyustira.housave.domain.model.LocationType
import neyustira.housave.feature.home.HomeFeedback
import neyustira.housave.feature.location.component.AddEditLocationModal
import neyustira.housave.feature.location.component.LocationPickerBottomSheet
import neyustira.housave.feature.location.component.locationTypeLabel
import neyustira.housave.feature.scanner.component.QrLabelPreviewModal
import java.io.File

@Composable
fun LocationDetailScreen(
    viewModel: LocationDetailViewModel,
    onNavigateBack: () -> Unit,
    onLocationClick: (String) -> Unit,
    onLocationDeleted: (String) -> Unit,
    modifier: Modifier = Modifier,
    onItemClick: ((String) -> Unit)? = null,
    onQrClick: ((Location) -> Unit)? = null,
    onScanQrClick: (() -> Unit)? = null,
    scannedLocationId: String? = null,
    onScannedLocationConsumed: () -> Unit = {},
    externalSnackbarMessage: String? = null,
    onExternalSnackbarShown: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val itemPendingMessage = stringResource(R.string.location_detail_item_pending)

    LaunchedEffect(scannedLocationId) {
        if (!scannedLocationId.isNullOrBlank()) {
            viewModel.onAction(LocationDetailAction.MovePendingItemToLocationById(scannedLocationId))
            onScannedLocationConsumed()
        }
    }

    LaunchedEffect(externalSnackbarMessage) {
        if (!externalSnackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(externalSnackbarMessage)
            onExternalSnackbarShown()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is LocationDetailUiEvent.LocationCreated -> {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.location_detail_created_snackbar, event.name)
                    )
                }
                is LocationDetailUiEvent.LocationUpdated -> {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.location_detail_updated_snackbar, event.name)
                    )
                }
                is LocationDetailUiEvent.LocationDeletedAndExit -> {
                    onLocationDeleted(event.name)
                }
                LocationDetailUiEvent.ShowDeleteError -> {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.location_delete_error)
                    )
                }
                is LocationDetailUiEvent.ShowItemFeedback -> {
                    val messageRes = when (event.feedback) {
                        HomeFeedback.STOCK_ERROR -> R.string.item_detail_stock_error
                        HomeFeedback.MOVE_SAME_LOCATION -> R.string.item_detail_move_same_location
                        HomeFeedback.MOVE_ERROR -> R.string.item_detail_move_error
                        HomeFeedback.UNDO_UNAVAILABLE -> R.string.item_detail_undo_unavailable
                        HomeFeedback.UNDO_ERROR -> R.string.item_detail_undo_error
                    }
                    snackbarHostState.showSnackbar(context.getString(messageRes))
                }
                is LocationDetailUiEvent.ShowMoveSuccess -> {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(
                            R.string.item_detail_moved_snackbar,
                            event.moveResult.toLocationName
                        ),
                        actionLabel = context.getString(R.string.item_detail_undo_action),
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onAction(LocationDetailAction.UndoMove(event.moveResult))
                    }
                }
                is LocationDetailUiEvent.ShowUndoSuccess -> {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.item_detail_undo_success, event.restoredLocationName)
                    )
                }
            }
        }
    }

    LocationDetailScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        resolvePhotoFile = viewModel::resolvePhotoFile,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        onLocationClick = onLocationClick,
        onItemClick = { itemId ->
            if (onItemClick != null) {
                onItemClick(itemId)
            } else {
                coroutineScope.launch { snackbarHostState.showSnackbar(itemPendingMessage) }
            }
        },
        onQrClick = { location ->
            if (onQrClick != null) {
                onQrClick(location)
            } else {
                viewModel.onAction(LocationDetailAction.OpenQrPreview)
            }
        },
        onScanQrClick = onScanQrClick,
        modifier = modifier
    )
}

@Composable
fun LocationDetailScreenContent(
    uiState: LocationDetailUiState,
    snackbarHostState: SnackbarHostState,
    resolvePhotoFile: (String?) -> File?,
    onAction: (LocationDetailAction) -> Unit,
    onNavigateBack: () -> Unit,
    onLocationClick: (String) -> Unit,
    onItemClick: (String) -> Unit,
    onQrClick: (Location) -> Unit,
    modifier: Modifier = Modifier,
    onScanQrClick: (() -> Unit)? = null
) {
    val currentLocation = uiState.location
    var showOverflowMenu by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            HousaveTopAppBar(
                title = currentLocation?.name.orEmpty(),
                onBackClick = onNavigateBack,
                actions = {
                    if (currentLocation != null) {
                        IconButton(
                            onClick = { onQrClick(currentLocation) },
                            modifier = Modifier.size(HousaveDimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = stringResource(R.string.cd_location_qr_action),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.size(HousaveDimens.MinTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.cd_location_more_actions),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.location_detail_menu_add_sub)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onAction(LocationDetailAction.OpenAddSubLocation)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.location_detail_menu_edit)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Edit, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onAction(LocationDetailAction.OpenEditLocation)
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.location_detail_menu_delete),
                                            color = HousaveTheme.semanticColors.onDangerContainer
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = HousaveTheme.semanticColors.onDangerContainer
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onAction(LocationDetailAction.RequestDelete)
                                    }
                                )
                            }
                        }
                    }
                }
            )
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
                        message = stringResource(R.string.location_detail_loading),
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                uiState.hasError -> {
                    HousaveErrorState(
                        title = stringResource(R.string.location_detail_error_title),
                        description = stringResource(R.string.location_detail_error_desc),
                        retryLabel = stringResource(R.string.location_picker_retry),
                        onRetry = { onAction(LocationDetailAction.Retry) },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                uiState.isNotFound || currentLocation == null -> {
                    HousaveEmptyState(
                        icon = Icons.Rounded.FolderOpen,
                        title = stringResource(R.string.location_detail_not_found_title),
                        description = stringResource(R.string.location_detail_not_found_desc),
                        actionLabel = stringResource(R.string.location_detail_back_home),
                        onAction = onNavigateBack,
                        illustrationRes = R.drawable.ill_empty_search,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                else -> {
                    LocationDetailList(
                        location = currentLocation,
                        breadcrumbs = uiState.breadcrumbs,
                        childLocations = uiState.childLocations,
                        subtreeItems = uiState.subtreeItems,
                        selectedTab = uiState.selectedTab,
                        todayUtcMidnightEpochMs = uiState.todayUtcMidnightEpochMs,
                        resolvePhotoFile = resolvePhotoFile,
                        onBreadcrumbClick = { clickedId ->
                            if (clickedId != currentLocation.id) {
                                onLocationClick(clickedId)
                            }
                        },
                        onSelectTab = { onAction(LocationDetailAction.SelectTab(it)) },
                        onChildLocationClick = onLocationClick,
                        onAddSubLocationClick = { onAction(LocationDetailAction.OpenAddSubLocation) },
                        onItemClick = { itemId -> onItemClick(itemId) },
                        onMoveClick = { item -> onAction(LocationDetailAction.OpenMovePicker(item)) },
                        onQuantityChange = { itemId, qty ->
                            onAction(LocationDetailAction.UpdateItemQuantity(itemId, qty))
                        }
                    )
                }
            }
        }
    }

    val editorState = uiState.editorState
    if (editorState != null) {
        AddEditLocationModal(
            state = editorState,
            allLocations = uiState.allLocations,
            resolvePhotoFile = resolvePhotoFile,
            onAction = { action -> onAction(LocationDetailAction.EditorAction(action)) }
        )
    }

    val deleteDialog = uiState.deleteDialog
    if (deleteDialog != null) {
        CascadeDeleteLocationDialog(
            state = deleteDialog,
            fallbackName = currentLocation?.name.orEmpty(),
            onDismiss = { onAction(LocationDetailAction.DismissDeleteDialog) },
            onRetry = { onAction(LocationDetailAction.RequestDelete) },
            onConfirm = { onAction(LocationDetailAction.ConfirmDelete) }
        )
    }

    val qrPreviewState = uiState.qrPreviewState
    if (qrPreviewState != null) {
        val context = LocalContext.current
        QrLabelPreviewModal(
            state = qrPreviewState,
            onDismissRequest = { onAction(LocationDetailAction.DismissQrPreview) },
            onSavePngClick = { onAction(LocationDetailAction.SaveQrLabelPng) },
            onPrintPdfClick = {
                val activity = context.findActivity()
                if (activity != null) {
                    onAction(LocationDetailAction.PrintQrLabelPdf(activity))
                }
            },
            onStoragePermissionDenied = { onAction(LocationDetailAction.QrStoragePermissionDenied) }
        )
    }

    val moveTarget = uiState.moveTargetItem
    if (moveTarget != null) {
        LocationPickerBottomSheet(
            title = stringResource(R.string.item_detail_move_picker_title),
            onDismissRequest = { onAction(LocationDetailAction.DismissMovePicker) },
            onLocationSelected = { selected ->
                if (selected != null) {
                    onAction(LocationDetailAction.MoveItemToLocation(selected))
                }
            },
            onScanQrClick = if (onScanQrClick != null) {
                {
                    onAction(LocationDetailAction.PrepareScanMove)
                    onScanQrClick()
                }
            } else {
                null
            }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun LocationDetailList(
    location: Location,
    breadcrumbs: List<Pair<String, String>>,
    childLocations: List<ChildLocationRowModel>,
    subtreeItems: List<ItemWithDetails>,
    selectedTab: LocationDetailTab,
    todayUtcMidnightEpochMs: Long,
    resolvePhotoFile: (String?) -> File?,
    onBreadcrumbClick: (String) -> Unit,
    onSelectTab: (LocationDetailTab) -> Unit,
    onChildLocationClick: (String) -> Unit,
    onAddSubLocationClick: () -> Unit,
    onItemClick: (String) -> Unit,
    onMoveClick: (ItemWithDetails) -> Unit,
    onQuantityChange: (String, Int) -> Unit
) {
    val accentColor = LocationIconMapper.parseColor(
        colorHex = location.colorHex,
        fallback = MaterialTheme.colorScheme.primary
    )
    val coverFile = resolvePhotoFile(location.photoPath)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = HousaveDimens.ScreenHorizontalPadding,
            vertical = HousaveDimens.Space16
        ),
        verticalArrangement = Arrangement.spacedBy(HousaveDimens.CardGap)
    ) {
        // Clickable breadcrumb bar
        item(key = "breadcrumbs") {
            BreadcrumbBar(
                segments = breadcrumbs,
                accentColor = accentColor,
                onSegmentClick = onBreadcrumbClick
            )
        }

        // Optional cover photo banner
        if (coverFile != null) {
            item(key = "cover_photo") {
                AsyncImage(
                    model = coverFile,
                    contentDescription = stringResource(R.string.cd_location_cover_banner, location.name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(HousaveRadius.Card))
                )
            }
        }

        // Location metadata header (type + real counts + optional notes)
        item(key = "meta_header") {
            LocationMetaHeader(
                location = location,
                subLocationCount = childLocations.size,
                itemCount = subtreeItems.size
            )
        }

        // Segmented control
        item(key = "tabs") {
            HousaveSegmentedControl(
                options = listOf(
                    stringResource(R.string.location_detail_tab_sublocations),
                    stringResource(R.string.location_detail_tab_items)
                ),
                selectedIndex = when (selectedTab) {
                    LocationDetailTab.SUB_LOCATIONS -> 0
                    LocationDetailTab.ITEMS -> 1
                },
                onOptionSelected = { index ->
                    onSelectTab(
                        if (index == 0) LocationDetailTab.SUB_LOCATIONS else LocationDetailTab.ITEMS
                    )
                }
            )
        }

        when (selectedTab) {
            LocationDetailTab.SUB_LOCATIONS -> {
                if (childLocations.isEmpty()) {
                    item(key = "empty_sublocations") {
                        HousaveEmptyState(
                            icon = Icons.Outlined.CreateNewFolder,
                            title = stringResource(R.string.location_detail_empty_sub_title),
                            description = stringResource(R.string.location_detail_empty_sub_desc),
                            actionLabel = stringResource(R.string.location_detail_menu_add_sub),
                            onAction = onAddSubLocationClick,
                            illustrationRes = R.drawable.ill_empty_sublocations
                        )
                    }
                } else {
                    items(
                        items = childLocations,
                        key = { it.location.id }
                    ) { row ->
                        SubLocationCard(
                            model = row,
                            resolvePhotoFile = resolvePhotoFile,
                            onClick = { onChildLocationClick(row.location.id) }
                        )
                    }
                }
            }

            LocationDetailTab.ITEMS -> {
                if (subtreeItems.isEmpty()) {
                    item(key = "empty_items") {
                        HousaveEmptyState(
                            icon = Icons.Outlined.Inventory2,
                            title = stringResource(R.string.location_detail_empty_items_title),
                            description = stringResource(R.string.location_detail_empty_items_desc),
                            illustrationRes = R.drawable.ill_empty_items
                        )
                    }
                } else {
                    items(
                        items = subtreeItems,
                        key = { it.item.id }
                    ) { itemWithDetails ->
                        HousaveItemCard(
                            itemWithDetails = itemWithDetails,
                            photoFile = resolvePhotoFile(itemWithDetails.item.coverPhotoPath),
                            todayUtcMidnightEpochMs = todayUtcMidnightEpochMs,
                            onClick = { onItemClick(itemWithDetails.item.id) },
                            onMoveClick = { onMoveClick(itemWithDetails) },
                            onQuantityChange = if (itemWithDetails.item.isConsumable) {
                                { qty -> onQuantityChange(itemWithDetails.item.id, qty) }
                            } else {
                                null
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BreadcrumbBar(
    segments: List<Pair<String, String>>,
    accentColor: androidx.compose.ui.graphics.Color,
    onSegmentClick: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(HousaveDimens.LocationAccentWidth)
                .height(20.dp)
                .clip(RoundedCornerShape(HousaveRadius.SmallControl))
                .background(accentColor)
        )
        Spacer(modifier = Modifier.width(HousaveDimens.Space10))
        segments.forEachIndexed { index, (id, label) ->
            val isCurrent = index == segments.lastIndex
            Surface(
                onClick = { onSegmentClick(id) },
                enabled = !isCurrent,
                shape = RoundedCornerShape(HousaveRadius.SmallControl),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = HousaveDimens.BorderWidth,
                    color = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.heightIn(min = HousaveDimens.MinTouchTarget)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = HousaveDimens.Space10)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!isCurrent) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(HousaveDimens.Space16)
                )
            }
        }
    }
}

@Composable
private fun LocationMetaHeader(
    location: Location,
    subLocationCount: Int,
    itemCount: Int
) {
    val accentColor = LocationIconMapper.parseColor(
        colorHex = location.colorHex,
        fallback = MaterialTheme.colorScheme.primary
    )
    Surface(
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(HousaveDimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
            ) {
                Box(
                    modifier = Modifier
                        .size(HousaveDimens.SheetActionIconBoxSize)
                        .clip(RoundedCornerShape(HousaveRadius.Input))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = LocationIconMapper.resolveIcon(location.iconName),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(HousaveDimens.Space24)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = locationTypeLabel(location.locationType),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val subLabel = if (subLocationCount == 0) {
                        stringResource(R.string.location_detail_sub_count_zero)
                    } else {
                        pluralStringResource(R.plurals.location_sub_count, subLocationCount, subLocationCount)
                    }
                    val itemLabel = if (itemCount == 0) {
                        stringResource(R.string.location_detail_item_count_zero)
                    } else {
                        pluralStringResource(R.plurals.location_item_count, itemCount, itemCount)
                    }
                    Text(
                        text = "$subLabel, $itemLabel",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (!location.notes.isNullOrBlank()) {
                Text(
                    text = location.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SubLocationCard(
    model: ChildLocationRowModel,
    resolvePhotoFile: (String?) -> File?,
    onClick: () -> Unit
) {
    val child = model.location
    val accentColor = LocationIconMapper.parseColor(
        colorHex = child.colorHex,
        fallback = MaterialTheme.colorScheme.primary
    )
    val thumbFile = resolvePhotoFile(child.photoPath)

    Surface(
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(HousaveRadius.Card))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = HousaveDimens.MinTouchTarget)
                .padding(HousaveDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (thumbFile != null) {
                AsyncImage(
                    model = thumbFile,
                    contentDescription = stringResource(R.string.cd_location_cover_banner, child.name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(HousaveDimens.ThumbnailSize)
                        .clip(RoundedCornerShape(HousaveRadius.Thumbnail))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(HousaveDimens.ThumbnailSize)
                        .clip(RoundedCornerShape(HousaveRadius.Thumbnail))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = LocationIconMapper.resolveIcon(child.iconName),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(HousaveDimens.Space24)
                    )
                }
            }

            Spacer(modifier = Modifier.width(HousaveDimens.Space12))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space2)
            ) {
                Text(
                    text = child.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subText = buildString {
                    append(locationTypeLabel(child.locationType))
                    if (model.childLocationCount > 0) {
                        append(" | ")
                        append(
                            pluralStringResource(
                                R.plurals.location_sub_count,
                                model.childLocationCount,
                                model.childLocationCount
                            )
                        )
                    }
                    if (model.itemCount > 0) {
                        append(" | ")
                        append(
                            pluralStringResource(
                                R.plurals.location_item_count,
                                model.itemCount,
                                model.itemCount
                            )
                        )
                    }
                }
                Text(
                    text = subText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(HousaveDimens.Space20)
            )
        }
    }
}

@Composable
private fun CascadeDeleteLocationDialog(
    state: DeleteConfirmationState,
    fallbackName: String,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onConfirm: () -> Unit
) {
    val semanticColors = HousaveTheme.semanticColors
    val displayName = state.summary?.locationName ?: fallbackName

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.location_delete_title, displayName),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            when {
                state.isLoading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(HousaveDimens.Space20),
                            strokeWidth = HousaveDimens.Space2,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.location_delete_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                state.hasError && state.summary == null -> {
                    Text(
                        text = stringResource(R.string.location_delete_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = semanticColors.onDangerContainer
                    )
                }

                else -> {
                    val summary = state.summary ?: LocationDeleteSummary(
                        locationId = "",
                        locationName = displayName,
                        descendantCount = 0,
                        itemCount = 0
                    )
                    val bodyText = if (summary.descendantCount == 0 && summary.itemCount == 0) {
                        stringResource(R.string.location_delete_body_empty)
                    } else {
                        val subText = pluralStringResource(
                            R.plurals.location_sub_count,
                            summary.descendantCount,
                            summary.descendantCount
                        )
                        val itemText = pluralStringResource(
                            R.plurals.location_item_count,
                            summary.itemCount,
                            summary.itemCount
                        )
                        stringResource(R.string.location_delete_body_counts, subText, itemText)
                    }
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isDeleting
            ) {
                Text(stringResource(R.string.location_delete_cancel))
            }
        },
        confirmButton = {
            if (state.hasError && state.summary == null) {
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.location_picker_retry))
                }
            } else {
                TextButton(
                    onClick = onConfirm,
                    enabled = !state.isLoading && !state.isDeleting && state.summary != null,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = semanticColors.onDangerContainer
                    )
                ) {
                    if (state.isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(HousaveDimens.Space16),
                            strokeWidth = HousaveDimens.Space2,
                            color = semanticColors.onDangerContainer
                        )
                    } else {
                        Text(stringResource(R.string.location_delete_confirm))
                    }
                }
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun LocationDetailScreenContentPreview() {
    val bedroom = Location(
        id = "loc-1",
        name = "Bedroom",
        locationType = LocationType.ROOM,
        depth = 0,
        pathIds = "/loc-1",
        fullPathName = "Bedroom",
        iconName = "bed",
        colorHex = "#4E342E",
        notes = "Main sleeping area and work corner.",
        createdAt = 0L,
        updatedAt = 0L
    )
    val desk = Location(
        id = "loc-2",
        parentId = "loc-1",
        name = "Work Desk",
        locationType = LocationType.FURNITURE,
        depth = 1,
        pathIds = "/loc-1/loc-2",
        fullPathName = "Bedroom > Work Desk",
        iconName = "desk",
        colorHex = "#6D4C41",
        createdAt = 0L,
        updatedAt = 0L
    )
    val sampleItem = ItemWithDetails(
        item = Item(
            id = "itm-1",
            locationId = "loc-2",
            name = "Passport",
            isConsumable = false,
            createdAt = 0L,
            updatedAt = 0L
        ),
        locationName = "Work Desk",
        locationFullPath = "Bedroom > Work Desk",
        locationPathIds = "/loc-1/loc-2",
        locationColorHex = "#6D4C41"
    )
    HousaveTheme {
        LocationDetailScreenContent(
            uiState = LocationDetailUiState(
                isLoading = false,
                location = bedroom,
                breadcrumbs = listOf("loc-1" to "Bedroom"),
                childLocations = listOf(
                    ChildLocationRowModel(
                        location = desk,
                        childLocationCount = 2,
                        itemCount = 4
                    )
                ),
                subtreeItems = listOf(sampleItem),
                allLocations = listOf(bedroom, desk)
            ),
            snackbarHostState = remember { SnackbarHostState() },
            resolvePhotoFile = { null },
            onAction = {},
            onNavigateBack = {},
            onLocationClick = {},
            onItemClick = {},
            onQrClick = {}
        )
    }
}
