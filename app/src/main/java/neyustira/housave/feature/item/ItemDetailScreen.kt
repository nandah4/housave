package neyustira.housave.feature.item

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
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
import neyustira.housave.core.common.DateFormatter
import neyustira.housave.core.common.RelativeTime
import neyustira.housave.core.designsystem.component.HousaveCompactOutlinedButton
import neyustira.housave.core.designsystem.component.HousaveEmptyState
import neyustira.housave.core.designsystem.component.HousaveErrorState
import neyustira.housave.core.designsystem.component.HousaveLoadingState
import neyustira.housave.core.designsystem.component.HousaveStatusBadge
import neyustira.housave.core.designsystem.component.HousaveStatusTone
import neyustira.housave.core.designsystem.component.HousaveTopAppBar
import neyustira.housave.core.designsystem.component.LocationAccentBlock
import neyustira.housave.core.designsystem.component.LocationIconMapper
import neyustira.housave.core.designsystem.component.QuantityStepper
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemPhoto
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.LocationHistory
import neyustira.housave.domain.model.PhotoType
import neyustira.housave.feature.location.component.LocationPickerBottomSheet
import java.io.File

@Composable
fun ItemDetailScreen(
    viewModel: ItemDetailViewModel,
    onNavigateBack: () -> Unit,
    onEditClick: (String) -> Unit,
    onNavigateToLocation: (String) -> Unit,
    onItemDeleted: (String) -> Unit,
    modifier: Modifier = Modifier,
    onScanQrClick: (() -> Unit)? = null,
    externalSnackbarMessage: String? = null,
    onExternalSnackbarShown: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val scanQrPendingMessage = stringResource(R.string.item_form_scan_qr_pending)

    LaunchedEffect(externalSnackbarMessage) {
        if (!externalSnackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(externalSnackbarMessage)
            onExternalSnackbarShown()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ItemDetailUiEvent.ShowFeedback -> {
                    snackbarHostState.showSnackbar(feedbackText(context, event.feedback))
                }
                is ItemDetailUiEvent.ShowMoveSuccess -> {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(
                            R.string.item_detail_moved_snackbar,
                            event.moveResult.toLocationName
                        ),
                        actionLabel = context.getString(R.string.item_detail_undo_action),
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onAction(ItemDetailAction.UndoMove(event.moveResult))
                    }
                }
                is ItemDetailUiEvent.ShowUndoSuccess -> {
                    snackbarHostState.showSnackbar(
                        context.getString(
                            R.string.item_detail_undo_success,
                            event.restoredLocationName
                        )
                    )
                }
                is ItemDetailUiEvent.ItemDeleted -> {
                    onItemDeleted(event.itemName)
                }
            }
        }
    }

    ItemDetailScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        resolvePhotoFile = viewModel::resolvePhotoFile,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        onEditClick = onEditClick,
        onNavigateToLocation = onNavigateToLocation,
        modifier = modifier
    )

    if (uiState.isMovePickerVisible) {
        LocationPickerBottomSheet(
            title = stringResource(R.string.item_detail_move_picker_title),
            onDismissRequest = { viewModel.onAction(ItemDetailAction.DismissMovePicker) },
            onLocationSelected = { selected ->
                if (selected != null) {
                    viewModel.onAction(ItemDetailAction.MoveToLocation(selected))
                }
            },
            onScanQrClick = {
                if (onScanQrClick != null) {
                    viewModel.onAction(ItemDetailAction.DismissMovePicker)
                    onScanQrClick()
                } else {
                    // TODO(D6.3): Launch QrScannerScreen for Quick Move destination on Day 6.
                    coroutineScope.launch { snackbarHostState.showSnackbar(scanQrPendingMessage) }
                }
            }
        )
    }

    if (uiState.isDeleteDialogVisible) {
        val itemName = uiState.itemWithDetails?.item?.name.orEmpty()
        DeleteItemConfirmationDialog(
            itemName = itemName,
            isDeleting = uiState.isDeleting,
            onDismiss = { viewModel.onAction(ItemDetailAction.DismissDeleteDialog) },
            onConfirm = { viewModel.onAction(ItemDetailAction.ConfirmDelete) }
        )
    }
}

@Composable
fun ItemDetailScreenContent(
    uiState: ItemDetailUiState,
    snackbarHostState: SnackbarHostState,
    resolvePhotoFile: (String?) -> File?,
    onAction: (ItemDetailAction) -> Unit,
    onNavigateBack: () -> Unit,
    onEditClick: (String) -> Unit,
    onNavigateToLocation: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemDetails = uiState.itemWithDetails
    val item = itemDetails?.item
    var showOverflowMenu by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            HousaveTopAppBar(
                title = stringResource(R.string.item_detail_title),
                onBackClick = onNavigateBack,
                actions = {
                    if (item != null) {
                        IconButton(
                            onClick = { onAction(ItemDetailAction.TogglePin) },
                            enabled = !uiState.isMutating,
                            modifier = Modifier.size(HousaveDimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = if (item.isPinned) {
                                    Icons.Rounded.PushPin
                                } else {
                                    Icons.Outlined.PushPin
                                },
                                contentDescription = stringResource(
                                    if (item.isPinned) {
                                        R.string.cd_item_unpin
                                    } else {
                                        R.string.cd_item_pin
                                    }
                                ),
                                tint = if (item.isPinned) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.size(HousaveDimens.MinTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.cd_item_more_actions),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.item_detail_menu_edit)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Edit, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onEditClick(item.id)
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.item_detail_menu_delete),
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
                                        onAction(ItemDetailAction.RequestDelete)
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
                        message = stringResource(R.string.item_detail_loading),
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                uiState.hasError -> {
                    HousaveErrorState(
                        title = stringResource(R.string.item_detail_error_title),
                        description = stringResource(R.string.item_detail_error_desc),
                        retryLabel = stringResource(R.string.location_picker_retry),
                        onRetry = { onAction(ItemDetailAction.Retry) },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                uiState.isNotFound || itemDetails == null -> {
                    HousaveEmptyState(
                        icon = Icons.Outlined.Inventory2,
                        title = stringResource(R.string.item_detail_not_found_title),
                        description = stringResource(R.string.item_detail_not_found_desc),
                        actionLabel = stringResource(R.string.item_detail_go_back),
                        onAction = onNavigateBack,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                else -> {
                    ItemDetailBody(
                        itemDetails = itemDetails,
                        photos = uiState.photos,
                        history = uiState.history,
                        resolvePhotoFile = resolvePhotoFile,
                        onNavigateToLocation = onNavigateToLocation,
                        onMoveClick = { onAction(ItemDetailAction.OpenMovePicker) },
                        onQuantityChange = { onAction(ItemDetailAction.UpdateQuantity(it)) },
                        onEditClick = { onEditClick(itemDetails.item.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemDetailBody(
    itemDetails: ItemWithDetails,
    photos: List<ItemPhoto>,
    history: List<LocationHistory>,
    resolvePhotoFile: (String?) -> File?,
    onNavigateToLocation: (String) -> Unit,
    onMoveClick: () -> Unit,
    onQuantityChange: (Int) -> Unit,
    onEditClick: () -> Unit
) {
    val item = itemDetails.item
    val displayPhotos = remember(photos, item.coverPhotoPath) {
        if (photos.isNotEmpty()) {
            photos
        } else if (!item.coverPhotoPath.isNullOrBlank()) {
            listOf(
                ItemPhoto(
                    id = "cover-${item.id}",
                    itemId = item.id,
                    filePath = item.coverPhotoPath,
                    photoType = PhotoType.ITEM,
                    isPrimary = true,
                    createdAt = item.createdAt
                )
            )
        } else {
            emptyList()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = HousaveDimens.ScreenHorizontalPadding,
            vertical = HousaveDimens.Space16
        ),
        verticalArrangement = Arrangement.spacedBy(HousaveDimens.CardGap)
    ) {
        // Photo Gallery
        item(key = "gallery") {
            ItemPhotoGallery(
                itemName = item.name,
                photos = displayPhotos,
                resolvePhotoFile = resolvePhotoFile
            )
        }

        // Title, Category & Honest Status Badges
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8),
                    verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space6)
                ) {
                    if (!itemDetails.categoryName.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(HousaveRadius.SmallControl),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = itemDetails.categoryName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(
                                    horizontal = HousaveDimens.Space8,
                                    vertical = HousaveDimens.Space4
                                )
                            )
                        }
                    }

                    if (item.isConsumable) {
                        val (stockLabel, stockTone) = resolveStockStatus(item)
                        HousaveStatusBadge(label = stockLabel, tone = stockTone)
                    }

                    item.expiryDate?.let { expiryMs ->
                        val (expiryLabel, expiryTone) = resolveExpiryStatus(expiryMs)
                        if (expiryLabel != null && expiryTone != null) {
                            HousaveStatusBadge(label = expiryLabel, tone = expiryTone)
                        }
                    }
                }
            }
        }

        // Location Card with Quick Move
        item(key = "location") {
            ItemLocationCard(
                itemDetails = itemDetails,
                onLocationClick = { onNavigateToLocation(item.locationId) },
                onMoveClick = onMoveClick
            )
        }

        // Quantity Card
        item(key = "quantity") {
            ItemQuantityCard(
                item = item,
                onQuantityChange = onQuantityChange,
                onEditClick = onEditClick
            )
        }

        // Details Section
        item(key = "details") {
            ItemDetailsSection(item = item)
        }

        // Last Seen Timeline (latest 5 moves)
        item(key = "history") {
            LocationHistorySection(
                history = history,
                accentColor = LocationIconMapper.parseColor(
                    itemDetails.locationColorHex,
                    MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}

@Composable
private fun ItemPhotoGallery(
    itemName: String,
    photos: List<ItemPhoto>,
    resolvePhotoFile: (String?) -> File?
) {
    if (photos.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(HousaveRadius.Card),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Inventory2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(HousaveDimens.Space8))
                Text(
                    text = stringResource(R.string.item_detail_no_photo),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { photos.size })
    Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(HousaveRadius.Card))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val photo = photos[pageIndex]
                val file = resolvePhotoFile(photo.filePath)
                Box(modifier = Modifier.fillMaxSize()) {
                    if (file != null) {
                        AsyncImage(
                            model = file,
                            contentDescription = stringResource(
                                R.string.cd_item_photo_page,
                                pageIndex + 1,
                                photos.size,
                                itemName
                            ),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(40.dp)
                                .align(Alignment.Center)
                        )
                    }

                    // High-contrast scrim pill keeps photo type readable over bright areas.
                    Surface(
                        shape = RoundedCornerShape(HousaveRadius.SmallControl),
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(HousaveDimens.Space12)
                    ) {
                        Text(
                            text = stringResource(
                                if (photo.photoType == PhotoType.ITEM) {
                                    R.string.item_form_photo_type_item
                                } else {
                                    R.string.item_form_photo_type_context
                                }
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(
                                horizontal = HousaveDimens.Space8,
                                vertical = HousaveDimens.Space4
                            )
                        )
                    }
                }
            }
        }

        if (photos.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(photos.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(HousaveDimens.PagerDotSize)
                            .width(if (active) HousaveDimens.PagerDotActiveWidth else HousaveDimens.PagerDotSize)
                            .clip(CircleShape)
                            .background(
                                if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun ItemLocationCard(
    itemDetails: ItemWithDetails,
    onLocationClick: () -> Unit,
    onMoveClick: () -> Unit
) {
    val accentColor = LocationIconMapper.parseColor(
        colorHex = itemDetails.locationColorHex,
        fallback = MaterialTheme.colorScheme.primary
    )
    Surface(
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(HousaveDimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.item_detail_location_section),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                HousaveCompactOutlinedButton(
                    text = stringResource(R.string.item_detail_move_action),
                    onClick = onMoveClick,
                    leadingIcon = Icons.AutoMirrored.Outlined.DriveFileMove
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = HousaveDimens.MinTouchTarget)
                    .clip(RoundedCornerShape(HousaveRadius.SmallControl))
                    .clickable(onClick = onLocationClick)
                    .padding(vertical = HousaveDimens.Space4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    LocationAccentBlock(
                        pathText = itemDetails.locationFullPath,
                        subtitle = stringResource(R.string.item_detail_location_tap_hint),
                        accentColor = accentColor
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
}

@Composable
private fun ItemQuantityCard(
    item: Item,
    onQuantityChange: (Int) -> Unit,
    onEditClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(HousaveDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space2)
            ) {
                Text(
                    text = stringResource(R.string.item_detail_quantity_section),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (item.isConsumable && item.minQuantity != null) {
                    Text(
                        text = stringResource(R.string.item_detail_min_qty_meta, item.minQuantity),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (!item.isConsumable) {
                    val qtyDisplay = buildString {
                        append(item.quantity)
                        if (!item.unit.isNullOrBlank()) {
                            append(" ")
                            append(item.unit)
                        }
                    }
                    Text(
                        text = qtyDisplay,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(HousaveDimens.Space12))

            if (item.isConsumable) {
                QuantityStepper(
                    quantity = item.quantity,
                    unit = item.unit,
                    onQuantityChange = onQuantityChange
                )
            } else {
                HousaveCompactOutlinedButton(
                    text = stringResource(R.string.item_detail_edit_qty_action),
                    onClick = onEditClick,
                    leadingIcon = Icons.Outlined.Edit
                )
            }
        }
    }
}

@Composable
private fun ItemDetailsSection(item: Item) {
    val hasAnyMetadata = item.purchaseDate != null ||
        item.expiryDate != null ||
        !item.qrCode.isNullOrBlank() ||
        !item.externalBarcode.isNullOrBlank() ||
        !item.description.isNullOrBlank()

    Surface(
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(HousaveDimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
        ) {
            Text(
                text = stringResource(R.string.item_detail_details_section),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (!hasAnyMetadata) {
                Text(
                    text = stringResource(R.string.item_detail_no_extra_details),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                item.purchaseDate?.let { epochMs ->
                    MetadataRow(
                        label = stringResource(R.string.item_detail_purchase_date_label),
                        value = DateFormatter.formatDateUtc(epochMs)
                    )
                }
                item.expiryDate?.let { epochMs ->
                    MetadataRow(
                        label = stringResource(R.string.item_detail_expiry_date_label),
                        value = DateFormatter.formatDateUtc(epochMs)
                    )
                }
                item.qrCode?.takeIf { it.isNotBlank() }?.let { code ->
                    MetadataRow(
                        label = stringResource(R.string.item_detail_qr_label),
                        value = code
                    )
                }
                item.externalBarcode?.takeIf { it.isNotBlank() }?.let { barcode ->
                    MetadataRow(
                        label = stringResource(R.string.item_detail_barcode_label),
                        value = barcode
                    )
                }
                item.description?.takeIf { it.isNotBlank() }?.let { notes ->
                    HorizontalDivider(
                        thickness = HousaveDimens.BorderWidth,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space4)) {
                        Text(
                            text = stringResource(R.string.item_detail_notes_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = HousaveDimens.Space12)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Chronological Last Seen timeline showing the latest moves for an item.
 */
@Composable
fun LocationHistorySection(
    history: List<LocationHistory>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(HousaveDimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(HousaveDimens.Space16)
                )
                Spacer(modifier = Modifier.width(HousaveDimens.Space8))
                Text(
                    text = stringResource(R.string.item_detail_history_section),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (history.isEmpty()) {
                Text(
                    text = stringResource(R.string.item_detail_history_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)) {
                    history.forEachIndexed { index, entry ->
                        val isLatest = index == 0
                        val barColor = if (isLatest) accentColor else MaterialTheme.colorScheme.outline
                        val label = if (!entry.fromLocationSnapshot.isNullOrBlank()) {
                            stringResource(
                                R.string.item_detail_history_moved,
                                entry.fromLocationSnapshot,
                                entry.toLocationSnapshot
                            )
                        } else {
                            stringResource(
                                R.string.item_detail_history_initial,
                                entry.toLocationSnapshot
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(HousaveDimens.LocationAccentWidth)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(HousaveRadius.SmallControl))
                                    .background(barColor)
                            )
                            Spacer(modifier = Modifier.width(HousaveDimens.Space10))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space2)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (isLatest) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = DateFormatter.relativeTime(entry.movedAt).asDisplayString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeleteItemConfirmationDialog(
    itemName: String,
    isDeleting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val semanticColors = HousaveTheme.semanticColors
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.item_detail_delete_title, itemName),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Text(
                text = stringResource(R.string.item_detail_delete_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !isDeleting,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = semanticColors.onDangerContainer
                ),
                modifier = Modifier.heightIn(min = HousaveDimens.MinTouchTarget)
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(HousaveDimens.Space16),
                        strokeWidth = HousaveDimens.Space2,
                        color = semanticColors.onDangerContainer
                    )
                } else {
                    Text(stringResource(R.string.item_detail_delete_confirm))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                modifier = Modifier.heightIn(min = HousaveDimens.MinTouchTarget)
            ) {
                Text(stringResource(R.string.item_detail_delete_cancel))
            }
        }
    )
}

@Composable
private fun RelativeTime.asDisplayString(): String = when (this) {
    RelativeTime.JustNow -> stringResource(R.string.time_just_now)
    is RelativeTime.MinutesAgo -> pluralStringResource(R.plurals.time_minutes_ago, minutes, minutes)
    is RelativeTime.HoursAgo -> pluralStringResource(R.plurals.time_hours_ago, hours, hours)
    RelativeTime.Yesterday -> stringResource(R.string.time_yesterday)
    is RelativeTime.DaysAgo -> pluralStringResource(R.plurals.time_days_ago, days, days)
    is RelativeTime.FormattedDate -> text
}

@Composable
private fun resolveStockStatus(item: Item): Pair<String, HousaveStatusTone> {
    return when {
        item.quantity <= 0 -> {
            stringResource(R.string.item_detail_status_out_of_stock) to HousaveStatusTone.Danger
        }
        item.minQuantity != null && item.quantity <= item.minQuantity -> {
            stringResource(R.string.item_detail_status_low_stock) to HousaveStatusTone.Warning
        }
        else -> {
            stringResource(R.string.item_detail_status_in_stock) to HousaveStatusTone.Success
        }
    }
}

@Composable
private fun resolveExpiryStatus(expiryEpochMs: Long): Pair<String?, HousaveStatusTone?> {
    val days = DateFormatter.daysUntilUtc(expiryEpochMs)
    return when {
        days < 0 -> stringResource(R.string.item_detail_status_expired) to HousaveStatusTone.Danger
        days == 0L -> stringResource(R.string.item_detail_status_expires_today) to HousaveStatusTone.Danger
        days <= 30L -> stringResource(R.string.item_detail_status_expires_in, days.toInt()) to HousaveStatusTone.Warning
        else -> null to null
    }
}

private fun feedbackText(context: android.content.Context, feedback: ItemDetailFeedback): String =
    when (feedback) {
        ItemDetailFeedback.PIN_ADDED -> context.getString(R.string.item_detail_pin_added)
        ItemDetailFeedback.PIN_REMOVED -> context.getString(R.string.item_detail_pin_removed)
        ItemDetailFeedback.PIN_ERROR -> context.getString(R.string.item_detail_pin_error)
        ItemDetailFeedback.STOCK_ERROR -> context.getString(R.string.item_detail_stock_error)
        ItemDetailFeedback.MOVE_SAME_LOCATION -> context.getString(R.string.item_detail_move_same_location)
        ItemDetailFeedback.MOVE_ERROR -> context.getString(R.string.item_detail_move_error)
        ItemDetailFeedback.UNDO_UNAVAILABLE -> context.getString(R.string.item_detail_undo_unavailable)
        ItemDetailFeedback.UNDO_ERROR -> context.getString(R.string.item_detail_undo_error)
        ItemDetailFeedback.DELETE_ERROR -> context.getString(R.string.item_detail_delete_error)
    }

@Preview(showBackground = true)
@Composable
private fun ItemDetailScreenContentPreview() {
    val now = System.currentTimeMillis()
    val sampleItem = Item(
        id = "item-1",
        locationId = "loc-2",
        categoryId = "cat-1",
        name = "Ibuprofen 400mg",
        description = "Take after meals. Spare blister pack inside first aid pouch.",
        quantity = 2,
        minQuantity = 2,
        unit = "strip",
        isConsumable = true,
        isPinned = true,
        pinnedAt = now,
        purchaseDate = now - 86_400_000L * 40,
        expiryDate = now + 86_400_000L * 14,
        qrCode = "HS-ITM-1A2B3C4D",
        createdAt = now - 86_400_000L * 40,
        updatedAt = now
    )
    val details = ItemWithDetails(
        item = sampleItem,
        locationName = "Medicine Box",
        locationFullPath = "Bathroom > Cabinet > Medicine Box",
        locationPathIds = "/r/c/loc-2",
        locationColorHex = "#4E342E",
        categoryName = "Medicine & First Aid"
    )
    val history = listOf(
        LocationHistory(
            id = "h1",
            itemId = "item-1",
            fromLocationId = "loc-1",
            toLocationId = "loc-2",
            fromLocationSnapshot = "Bedroom > Nightstand",
            toLocationSnapshot = "Bathroom > Cabinet > Medicine Box",
            movedAt = now - 86_400_000L * 2
        ),
        LocationHistory(
            id = "h2",
            itemId = "item-1",
            fromLocationId = null,
            toLocationId = "loc-1",
            fromLocationSnapshot = null,
            toLocationSnapshot = "Bedroom > Nightstand",
            movedAt = now - 86_400_000L * 40
        )
    )
    HousaveTheme {
        ItemDetailScreenContent(
            uiState = ItemDetailUiState(
                isLoading = false,
                itemWithDetails = details,
                history = history
            ),
            snackbarHostState = remember { SnackbarHostState() },
            resolvePhotoFile = { null },
            onAction = {},
            onNavigateBack = {},
            onEditClick = {},
            onNavigateToLocation = {}
        )
    }
}
