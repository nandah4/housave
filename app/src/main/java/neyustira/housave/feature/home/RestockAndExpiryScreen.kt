package neyustira.housave.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import neyustira.housave.R
import neyustira.housave.core.designsystem.component.HousaveEmptyState
import neyustira.housave.core.designsystem.component.HousaveErrorState
import neyustira.housave.core.designsystem.component.HousaveItemCard
import neyustira.housave.core.designsystem.component.HousaveLoadingState
import neyustira.housave.core.designsystem.component.HousaveSegmentedControl
import neyustira.housave.core.designsystem.component.HousaveTopAppBar
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemStatusEvaluator
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.feature.location.component.LocationPickerBottomSheet
import java.io.File

@Composable
fun RestockAndExpiryScreen(
    viewModel: RestockAndExpiryViewModel,
    onNavigateBack: () -> Unit,
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onScanQrClick: (() -> Unit)? = null,
    scannedLocationId: String? = null,
    onScannedLocationConsumed: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(scannedLocationId) {
        if (!scannedLocationId.isNullOrBlank()) {
            viewModel.onAction(RestockAndExpiryAction.MovePendingItemToLocationById(scannedLocationId))
            onScannedLocationConsumed()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is RestockAndExpiryUiEvent.ShowFeedback -> {
                    val messageRes = when (event.feedback) {
                        HomeFeedback.STOCK_ERROR -> R.string.item_detail_stock_error
                        HomeFeedback.MOVE_SAME_LOCATION -> R.string.item_detail_move_same_location
                        HomeFeedback.MOVE_ERROR -> R.string.item_detail_move_error
                        HomeFeedback.UNDO_UNAVAILABLE -> R.string.item_detail_undo_unavailable
                        HomeFeedback.UNDO_ERROR -> R.string.item_detail_undo_error
                    }
                    snackbarHostState.showSnackbar(context.getString(messageRes))
                }

                is RestockAndExpiryUiEvent.ShowMoveSuccess -> {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(
                            R.string.item_detail_moved_snackbar,
                            event.moveResult.toLocationName
                        ),
                        actionLabel = context.getString(R.string.item_detail_undo_action),
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onAction(RestockAndExpiryAction.UndoMove(event.moveResult))
                    }
                }

                is RestockAndExpiryUiEvent.ShowUndoSuccess -> {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.item_detail_undo_success, event.restoredLocationName)
                    )
                }
            }
        }
    }

    RestockAndExpiryScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        resolvePhotoFile = viewModel::resolvePhotoFile,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        onItemClick = onItemClick,
        modifier = modifier
    )

    if (uiState.moveTargetItem != null) {
        LocationPickerBottomSheet(
            title = stringResource(R.string.item_detail_move_picker_title),
            onDismissRequest = { viewModel.onAction(RestockAndExpiryAction.DismissMovePicker) },
            onLocationSelected = { selected ->
                if (selected != null) {
                    viewModel.onAction(RestockAndExpiryAction.MoveItemToLocation(selected))
                }
            },
            onScanQrClick = if (onScanQrClick != null) {
                {
                    viewModel.onAction(RestockAndExpiryAction.PrepareScanMove)
                    onScanQrClick()
                }
            } else {
                null
            }
        )
    }
}

@Composable
fun RestockAndExpiryScreenContent(
    uiState: RestockAndExpiryUiState,
    snackbarHostState: SnackbarHostState,
    resolvePhotoFile: (String?) -> File?,
    onAction: (RestockAndExpiryAction) -> Unit,
    onNavigateBack: () -> Unit,
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val buyLabel = stringResource(R.string.restock_tab_need_to_buy)
    val expiringLabel = stringResource(R.string.restock_tab_expiring)

    val tabOptions = listOf(
        if (uiState.needToBuyItems.isNotEmpty()) "$buyLabel (${uiState.needToBuyItems.size})" else buyLabel,
        if (uiState.expiringItems.isNotEmpty()) "$expiringLabel (${uiState.expiringItems.size})" else expiringLabel
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            HousaveTopAppBar(
                title = stringResource(R.string.restock_title),
                onBackClick = onNavigateBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            HousaveSegmentedControl(
                options = tabOptions,
                selectedIndex = when (uiState.selectedTab) {
                    RestockTab.NEED_TO_BUY -> 0
                    RestockTab.EXPIRING_SOON -> 1
                },
                onOptionSelected = { index ->
                    onAction(
                        RestockAndExpiryAction.SelectTab(
                            if (index == 0) RestockTab.NEED_TO_BUY else RestockTab.EXPIRING_SOON
                        )
                    )
                },
                modifier = Modifier.padding(
                    horizontal = HousaveDimens.ScreenHorizontalPadding,
                    vertical = HousaveDimens.Space12
                )
            )

            Box(modifier = Modifier.weight(1f)) {
                when {
                    uiState.isLoading -> {
                        HousaveLoadingState(
                            message = stringResource(R.string.restock_loading),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    uiState.hasError -> {
                        HousaveErrorState(
                            title = stringResource(R.string.restock_error_title),
                            description = stringResource(R.string.restock_error_desc),
                            retryLabel = stringResource(R.string.location_picker_retry),
                            onRetry = { onAction(RestockAndExpiryAction.Retry) },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    uiState.selectedTab == RestockTab.NEED_TO_BUY && uiState.needToBuyItems.isEmpty() -> {
                        HousaveEmptyState(
                            icon = Icons.Outlined.ShoppingBag,
                            title = stringResource(R.string.restock_empty_buy_title),
                            description = stringResource(R.string.restock_empty_buy_desc),
                            illustrationRes = R.drawable.ill_empty_all_clear,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    uiState.selectedTab == RestockTab.EXPIRING_SOON && uiState.expiringItems.isEmpty() -> {
                        HousaveEmptyState(
                            icon = Icons.Outlined.EventAvailable,
                            title = stringResource(R.string.restock_empty_expiring_title),
                            description = stringResource(R.string.restock_empty_expiring_desc),
                            illustrationRes = R.drawable.ill_empty_all_clear,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    else -> {
                        val listItems = when (uiState.selectedTab) {
                            RestockTab.NEED_TO_BUY -> uiState.needToBuyItems
                            RestockTab.EXPIRING_SOON -> uiState.expiringItems
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = HousaveDimens.ScreenHorizontalPadding,
                                end = HousaveDimens.ScreenHorizontalPadding,
                                bottom = HousaveDimens.Space24
                            ),
                            verticalArrangement = Arrangement.spacedBy(HousaveDimens.CardGap)
                        ) {
                            items(
                                items = listItems,
                                key = { it.item.id }
                            ) { itemWithDetails ->
                                HousaveItemCard(
                                    itemWithDetails = itemWithDetails,
                                    photoFile = resolvePhotoFile(itemWithDetails.item.coverPhotoPath),
                                    todayUtcMidnightEpochMs = uiState.todayUtcMidnightEpochMs,
                                    preferExpiryBadge = uiState.selectedTab == RestockTab.EXPIRING_SOON,
                                    onClick = { onItemClick(itemWithDetails.item.id) },
                                    onMoveClick = {
                                        onAction(RestockAndExpiryAction.OpenMovePicker(itemWithDetails))
                                    },
                                    onQuantityChange = if (itemWithDetails.item.isConsumable) {
                                        { qty ->
                                            onAction(
                                                RestockAndExpiryAction.UpdateItemQuantity(
                                                    itemWithDetails.item.id,
                                                    qty
                                                )
                                            )
                                        }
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
    }
}

@Preview(showBackground = true)
@Composable
private fun RestockAndExpiryScreenContentPreview() {
    val todayUtc = 1_775_001_600_000L
    val lowSoap = ItemWithDetails(
        item = Item(
            id = "r1",
            locationId = "l1",
            name = "Dish Soap",
            quantity = 0,
            minQuantity = 1,
            unit = "bottle",
            isConsumable = true,
            createdAt = todayUtc,
            updatedAt = todayUtc
        ),
        locationName = "Under Sink",
        locationFullPath = "Kitchen > Under Sink",
        locationPathIds = "/k/s",
        categoryName = "Kitchen"
    )
    val expiringMed = ItemWithDetails(
        item = Item(
            id = "r2",
            locationId = "l2",
            name = "Bandage Pack",
            quantity = 1,
            minQuantity = 1,
            unit = "box",
            isConsumable = true,
            expiryDate = todayUtc + (4L * ItemStatusEvaluator.MILLIS_PER_DAY),
            createdAt = todayUtc,
            updatedAt = todayUtc
        ),
        locationName = "First Aid Box",
        locationFullPath = "Bathroom > First Aid Box",
        locationPathIds = "/b/f",
        categoryName = "Medicine & First Aid"
    )
    HousaveTheme {
        RestockAndExpiryScreenContent(
            uiState = RestockAndExpiryUiState(
                isLoading = false,
                selectedTab = RestockTab.NEED_TO_BUY,
                needToBuyItems = listOf(lowSoap, expiringMed),
                expiringItems = listOf(expiringMed),
                todayUtcMidnightEpochMs = todayUtc
            ),
            snackbarHostState = remember { SnackbarHostState() },
            resolvePhotoFile = { null },
            onAction = {},
            onNavigateBack = {},
            onItemClick = {}
        )
    }
}
