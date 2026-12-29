package neyustira.housave.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import neyustira.housave.R
import neyustira.housave.core.designsystem.component.HousaveEmptyState
import neyustira.housave.core.designsystem.component.HousaveErrorState
import neyustira.housave.core.designsystem.component.HousaveItemCard
import neyustira.housave.core.designsystem.component.HousaveLoadingState
import neyustira.housave.core.designsystem.component.HousaveSegmentedControl
import neyustira.housave.core.designsystem.component.LocationIconMapper
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.Category
import neyustira.housave.domain.model.ExpiryStatus
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemFilter
import neyustira.housave.domain.model.ItemSort
import neyustira.housave.domain.model.ItemStatusEvaluator
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.model.StockStatus
import neyustira.housave.feature.home.component.FilterSortBottomSheet
import neyustira.housave.feature.home.component.displayLabel
import neyustira.housave.feature.location.component.LocationPickerBottomSheet
import neyustira.housave.feature.location.component.locationTypeLabel
import java.io.File

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    snackbarHostState: SnackbarHostState,
    onLocationClick: (String) -> Unit,
    onItemClick: (String) -> Unit,
    onOpenRestock: (Int) -> Unit,
    onAddItemClick: () -> Unit,
    modifier: Modifier = Modifier,
    onScanQrClick: (() -> Unit)? = null,
    scannedLocationId: String? = null,
    onScannedLocationConsumed: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(scannedLocationId) {
        if (!scannedLocationId.isNullOrBlank()) {
            viewModel.onAction(HomeAction.MovePendingItemToLocationById(scannedLocationId))
            onScannedLocationConsumed()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeUiEvent.ShowFeedback -> {
                    val messageRes = when (event.feedback) {
                        HomeFeedback.STOCK_ERROR -> R.string.item_detail_stock_error
                        HomeFeedback.MOVE_SAME_LOCATION -> R.string.item_detail_move_same_location
                        HomeFeedback.MOVE_ERROR -> R.string.item_detail_move_error
                        HomeFeedback.UNDO_UNAVAILABLE -> R.string.item_detail_undo_unavailable
                        HomeFeedback.UNDO_ERROR -> R.string.item_detail_undo_error
                    }
                    snackbarHostState.showSnackbar(context.getString(messageRes))
                }

                is HomeUiEvent.ShowMoveSuccess -> {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(
                            R.string.item_detail_moved_snackbar,
                            event.moveResult.toLocationName
                        ),
                        actionLabel = context.getString(R.string.item_detail_undo_action),
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onAction(HomeAction.UndoMove(event.moveResult))
                    }
                }

                is HomeUiEvent.ShowUndoSuccess -> {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.item_detail_undo_success, event.restoredLocationName)
                    )
                }
            }
        }
    }

    HomeScreenContent(
        uiState = uiState,
        resolvePhotoFile = viewModel::resolvePhotoFile,
        onAction = viewModel::onAction,
        onLocationClick = onLocationClick,
        onItemClick = onItemClick,
        onOpenRestock = onOpenRestock,
        onAddItemClick = onAddItemClick,
        modifier = modifier
    )

    if (uiState.isFilterSheetVisible) {
        FilterSortBottomSheet(
            currentFilter = uiState.filter,
            categories = uiState.categories,
            onApply = { updatedFilter -> viewModel.onAction(HomeAction.ApplyFilter(updatedFilter)) },
            onDismissRequest = { viewModel.onAction(HomeAction.DismissFilterSheet) }
        )
    }

    val moveTarget = uiState.moveTargetItem
    if (moveTarget != null) {
        LocationPickerBottomSheet(
            title = stringResource(R.string.item_detail_move_picker_title),
            onDismissRequest = { viewModel.onAction(HomeAction.DismissMovePicker) },
            onLocationSelected = { selected ->
                if (selected != null) {
                    viewModel.onAction(HomeAction.MoveItemToLocation(selected))
                }
            },
            onScanQrClick = if (onScanQrClick != null) {
                {
                    viewModel.onAction(HomeAction.PrepareScanMove)
                    onScanQrClick()
                }
            } else {
                null
            }
        )
    }
}

@Composable
fun HomeScreenContent(
    uiState: HomeUiState,
    resolvePhotoFile: (String?) -> File?,
    onAction: (HomeAction) -> Unit,
    onLocationClick: (String) -> Unit,
    onItemClick: (String) -> Unit,
    onOpenRestock: (Int) -> Unit,
    onAddItemClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val searchFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(uiState.shouldFocusSearch) {
        if (uiState.shouldFocusSearch) {
            searchFocusRequester.requestFocus()
            onAction(HomeAction.SearchFocusConsumed)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        HomeSearchHeader(
            query = uiState.searchQuery,
            activeFilterCount = uiState.activeFilterCount,
            focusRequester = searchFocusRequester,
            onQueryChange = { onAction(HomeAction.SearchQueryChanged(it)) },
            onClearQuery = {
                onAction(HomeAction.ClearSearch)
                focusManager.clearFocus()
            },
            onSearchSubmit = { focusManager.clearFocus() },
            onFilterClick = { onAction(HomeAction.OpenFilterSheet) }
        )

        if (uiState.isSearching) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                uiState.isLoading -> {
                    HousaveLoadingState(
                        message = stringResource(R.string.home_loading),
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                uiState.hasError -> {
                    HousaveErrorState(
                        title = stringResource(R.string.home_error_title),
                        description = stringResource(R.string.home_error_desc),
                        retryLabel = stringResource(R.string.location_picker_retry),
                        onRetry = { onAction(HomeAction.Retry) },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                uiState.isSearchOrFilterActive -> {
                    HomeSearchResultsList(
                        uiState = uiState,
                        resolvePhotoFile = resolvePhotoFile,
                        onAction = onAction,
                        onLocationClick = onLocationClick,
                        onItemClick = onItemClick
                    )
                }

                else -> {
                    HomeBrowseList(
                        uiState = uiState,
                        resolvePhotoFile = resolvePhotoFile,
                        onAction = onAction,
                        onLocationClick = onLocationClick,
                        onItemClick = onItemClick,
                        onOpenRestock = onOpenRestock,
                        onAddItemClick = onAddItemClick
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSearchHeader(
    query: String,
    activeFilterCount: Int,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onSearchSubmit: () -> Unit,
    onFilterClick: () -> Unit
) {
    val filterActiveCd = stringResource(R.string.cd_filter_active_dot)
    val filterCd = stringResource(R.string.cd_filter_button)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = HousaveDimens.ScreenHorizontalPadding,
                        vertical = HousaveDimens.Space10
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = HousaveDimens.MinTouchTarget),
                    shape = RoundedCornerShape(HousaveRadius.Input),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = HousaveDimens.BorderWidth,
                        color = MaterialTheme.colorScheme.outline
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = HousaveDimens.Space12, end = HousaveDimens.Space4),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(HousaveDimens.Space20)
                        )
                        Spacer(modifier = Modifier.width(HousaveDimens.Space8))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = HousaveDimens.Space10),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.home_search_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                            )
                        }
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = onClearQuery,
                                modifier = Modifier.size(HousaveDimens.MinTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(HousaveDimens.Space20)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(HousaveDimens.Space8))
                        }
                    }
                }

                Surface(
                    onClick = onFilterClick,
                    shape = RoundedCornerShape(HousaveRadius.Input),
                    color = if (activeFilterCount > 0) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = HousaveDimens.BorderWidth,
                        color = if (activeFilterCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier
                        .size(HousaveDimens.MinTouchTarget)
                        .semantics {
                            contentDescription = if (activeFilterCount > 0) {
                                "$filterCd, $filterActiveCd"
                            } else {
                                filterCd
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(HousaveDimens.Space20)
                        )
                        if (activeFilterCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = HousaveDimens.Space8, end = HousaveDimens.Space8)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                thickness = HousaveDimens.BorderWidth,
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
private fun HomeBrowseList(
    uiState: HomeUiState,
    resolvePhotoFile: (String?) -> File?,
    onAction: (HomeAction) -> Unit,
    onLocationClick: (String) -> Unit,
    onItemClick: (String) -> Unit,
    onOpenRestock: (Int) -> Unit,
    onAddItemClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = HousaveDimens.Space16),
        verticalArrangement = Arrangement.spacedBy(HousaveDimens.CardGap)
    ) {
        if (uiState.pinnedItems.isNotEmpty()) {
            item(key = "pinned_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = HousaveDimens.ScreenHorizontalPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space6)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(HousaveDimens.Space16)
                    )
                    Text(
                        text = stringResource(R.string.home_pinned_section),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            item(key = "pinned_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = HousaveDimens.ScreenHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
                ) {
                    items(
                        items = uiState.pinnedItems,
                        key = { it.item.id }
                    ) { pinned ->
                        PinnedEssentialCard(
                            itemWithDetails = pinned,
                            photoFile = resolvePhotoFile(pinned.item.coverPhotoPath),
                            onClick = { onItemClick(pinned.item.id) }
                        )
                    }
                }
            }
        }

        item(key = "restock_shortcut") {
            val targetTab = if (uiState.needRestockCount == 0 && uiState.expiringSoonCount > 0) 1 else 0
            RestockShortcutCard(
                needRestockCount = uiState.needRestockCount,
                expiringSoonCount = uiState.expiringSoonCount,
                onClick = { onOpenRestock(targetTab) },
                modifier = Modifier.padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
            )
        }

        item(key = "home_tabs") {
            HousaveSegmentedControl(
                options = listOf(
                    stringResource(R.string.home_tab_locations),
                    stringResource(R.string.home_tab_stuffs)
                ),
                selectedIndex = when (uiState.selectedTab) {
                    HomeTab.LOCATIONS -> 0
                    HomeTab.STUFFS -> 1
                },
                onOptionSelected = { index ->
                    onAction(
                        HomeAction.SelectTab(
                            if (index == 0) HomeTab.LOCATIONS else HomeTab.STUFFS
                        )
                    )
                },
                modifier = Modifier.padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
            )
        }

        when (uiState.selectedTab) {
            HomeTab.LOCATIONS -> {
                if (uiState.rootLocations.isEmpty()) {
                    item(key = "empty_locations") {
                        HousaveEmptyState(
                            icon = Icons.Outlined.Home,
                            title = stringResource(R.string.home_empty_locations_title),
                            description = stringResource(R.string.home_empty_locations_desc),
                            actionLabel = stringResource(R.string.home_empty_items_action),
                            onAction = onAddItemClick,
                            illustrationRes = R.drawable.ill_empty_locations
                        )
                    }
                } else {
                    items(
                        items = uiState.rootLocations,
                        key = { it.location.id }
                    ) { row ->
                        HomeLocationCard(
                            location = row.location,
                            photoFile = resolvePhotoFile(row.location.photoPath),
                            childLocationCount = row.childLocationCount,
                            itemCount = row.itemCount,
                            onClick = { onLocationClick(row.location.id) },
                            modifier = Modifier.padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
                        )
                    }
                }
            }

            HomeTab.STUFFS -> {
                if (uiState.allItems.isEmpty()) {
                    item(key = "empty_items") {
                        HousaveEmptyState(
                            icon = Icons.Outlined.Inventory2,
                            title = stringResource(R.string.home_empty_items_title),
                            description = stringResource(R.string.home_empty_items_desc),
                            actionLabel = stringResource(R.string.home_empty_items_action),
                            onAction = onAddItemClick,
                            illustrationRes = R.drawable.ill_empty_items
                        )
                    }
                } else {
                    items(
                        items = uiState.allItems,
                        key = { it.item.id }
                    ) { itemWithDetails ->
                        HousaveItemCard(
                            itemWithDetails = itemWithDetails,
                            photoFile = resolvePhotoFile(itemWithDetails.item.coverPhotoPath),
                            todayUtcMidnightEpochMs = uiState.todayUtcMidnightEpochMs,
                            onClick = { onItemClick(itemWithDetails.item.id) },
                            onMoveClick = { onAction(HomeAction.OpenMovePicker(itemWithDetails)) },
                            onQuantityChange = if (itemWithDetails.item.isConsumable) {
                                { qty ->
                                    onAction(HomeAction.UpdateItemQuantity(itemWithDetails.item.id, qty))
                                }
                            } else {
                                null
                            },
                            modifier = Modifier.padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSearchResultsList(
    uiState: HomeUiState,
    resolvePhotoFile: (String?) -> File?,
    onAction: (HomeAction) -> Unit,
    onLocationClick: (String) -> Unit,
    onItemClick: (String) -> Unit
) {
    val hasActiveFilterChips = uiState.filter.hasActiveFilters ||
        uiState.filter.sort != ItemSort.RECENTLY_UPDATED
    val isCompletelyEmpty = uiState.matchingLocations.isEmpty() && uiState.searchResultItems.isEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = HousaveDimens.Space12),
        verticalArrangement = Arrangement.spacedBy(HousaveDimens.CardGap)
    ) {
        if (hasActiveFilterChips) {
            item(key = "active_filter_strip") {
                ActiveFilterChipsRow(
                    filter = uiState.filter,
                    categories = uiState.categories,
                    onAction = onAction
                )
            }
        }

        if (isCompletelyEmpty && !uiState.isSearching) {
            item(key = "search_empty") {
                val isFilterDriven = uiState.searchQuery.isBlank() &&
                    (uiState.filter.hasActiveFilters || uiState.filter.sort != ItemSort.RECENTLY_UPDATED)
                HousaveEmptyState(
                    icon = Icons.Outlined.SearchOff,
                    title = stringResource(
                        if (isFilterDriven) R.string.home_empty_filtered_title
                        else R.string.home_empty_search_title
                    ),
                    description = stringResource(
                        if (isFilterDriven) R.string.home_empty_filtered_desc
                        else R.string.home_empty_search_desc
                    ),
                    actionLabel = stringResource(
                        if (isFilterDriven) R.string.home_empty_filtered_action
                        else R.string.home_empty_search_action
                    ),
                    onAction = {
                        if (isFilterDriven) {
                            onAction(HomeAction.ResetFilters)
                        } else {
                            onAction(HomeAction.ClearSearch)
                        }
                    },
                    illustrationRes = R.drawable.ill_empty_search
                )
            }
            return@LazyColumn
        }

        if (uiState.matchingLocations.isNotEmpty()) {
            item(key = "matching_locations_header") {
                Text(
                    text = stringResource(R.string.home_matching_locations_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
                )
            }
            items(
                items = uiState.matchingLocations,
                key = { "loc-${it.id}" }
            ) { location ->
                HomeSearchLocationRow(
                    location = location,
                    photoFile = resolvePhotoFile(location.photoPath),
                    onClick = { onLocationClick(location.id) },
                    modifier = Modifier.padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
                )
            }
        }

        if (uiState.searchResultItems.isNotEmpty()) {
            item(key = "matching_stuffs_header") {
                Text(
                    text = stringResource(R.string.home_matching_stuffs_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
                )
            }
            items(
                items = uiState.searchResultItems,
                key = { it.item.id }
            ) { itemWithDetails ->
                HousaveItemCard(
                    itemWithDetails = itemWithDetails,
                    photoFile = resolvePhotoFile(itemWithDetails.item.coverPhotoPath),
                    todayUtcMidnightEpochMs = uiState.todayUtcMidnightEpochMs,
                    onClick = { onItemClick(itemWithDetails.item.id) },
                    onMoveClick = { onAction(HomeAction.OpenMovePicker(itemWithDetails)) },
                    onQuantityChange = if (itemWithDetails.item.isConsumable) {
                        { qty ->
                            onAction(HomeAction.UpdateItemQuantity(itemWithDetails.item.id, qty))
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
                )
            }
        }
    }
}

private data class ActiveChipModel(
    val id: String,
    val label: String,
    val onRemove: () -> Unit
)

@Composable
private fun ActiveFilterChipsRow(
    filter: ItemFilter,
    categories: List<Category>,
    onAction: (HomeAction) -> Unit
) {
    val categoryMap = remember(categories) { categories.associateBy { it.id } }
    val chips = mutableListOf<ActiveChipModel>()

    if (filter.stockStatus != StockStatus.ALL) {
        chips.add(
            ActiveChipModel(
                id = "stock-${filter.stockStatus.name}",
                label = filter.stockStatus.displayLabel(),
                onRemove = { onAction(HomeAction.ClearStockFilter) }
            )
        )
    }
    if (filter.expiryStatus != ExpiryStatus.ALL) {
        chips.add(
            ActiveChipModel(
                id = "expiry-${filter.expiryStatus.name}",
                label = filter.expiryStatus.displayLabel(),
                onRemove = { onAction(HomeAction.ClearExpiryFilter) }
            )
        )
    }
    if (filter.consumablesOnly) {
        chips.add(
            ActiveChipModel(
                id = "consumables",
                label = stringResource(R.string.filter_consumables_only),
                onRemove = { onAction(HomeAction.ClearConsumablesOnly) }
            )
        )
    }
    filter.categoryIds.forEach { catId ->
        val catName = categoryMap[catId]?.name ?: return@forEach
        chips.add(
            ActiveChipModel(
                id = "cat-$catId",
                label = catName,
                onRemove = { onAction(HomeAction.RemoveCategoryFilter(catId)) }
            )
        )
    }
    if (filter.sort != ItemSort.RECENTLY_UPDATED) {
        chips.add(
            ActiveChipModel(
                id = "sort-${filter.sort.name}",
                label = filter.sort.displayLabel(),
                onRemove = {
                    onAction(
                        HomeAction.ApplyFilter(filter.copy(sort = ItemSort.RECENTLY_UPDATED))
                    )
                }
            )
        )
    }

    if (chips.isEmpty()) return

    LazyRow(
        contentPadding = PaddingValues(horizontal = HousaveDimens.ScreenHorizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(items = chips, key = { it.id }) { chip ->
            val removeCd = stringResource(R.string.cd_remove_filter, chip.label)
            Surface(
                onClick = chip.onRemove,
                shape = RoundedCornerShape(HousaveRadius.SmallControl),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .heightIn(min = HousaveDimens.MinTouchTarget)
                    .semantics { contentDescription = removeCd }
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = HousaveDimens.Space10,
                        vertical = HousaveDimens.Space8
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space6)
                ) {
                    Text(
                        text = chip.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        item(key = "clear_all") {
            Surface(
                onClick = { onAction(HomeAction.ResetFilters) },
                shape = RoundedCornerShape(HousaveRadius.SmallControl),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline),
                modifier = Modifier.heightIn(min = HousaveDimens.MinTouchTarget)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = HousaveDimens.Space12)
                ) {
                    Text(
                        text = stringResource(R.string.home_filter_clear_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PinnedEssentialCard(
    itemWithDetails: ItemWithDetails,
    photoFile: File?,
    onClick: () -> Unit
) {
    val item = itemWithDetails.item
    val accentColor = LocationIconMapper.parseColor(
        colorHex = itemWithDetails.locationColorHex,
        fallback = MaterialTheme.colorScheme.primary
    )

    Surface(
        modifier = Modifier
            .width(184.dp)
            .clip(RoundedCornerShape(HousaveRadius.Card))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(HousaveDimens.Space12),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
            ) {
                if (photoFile != null) {
                    AsyncImage(
                        model = photoFile,
                        contentDescription = stringResource(R.string.cd_item_thumbnail, item.name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(HousaveRadius.SmallControl))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(HousaveRadius.SmallControl))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(HousaveDimens.Space20)
                        )
                    }
                }
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(HousaveDimens.LocationAccentWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(HousaveRadius.SmallControl))
                        .background(accentColor)
                )
                Spacer(modifier = Modifier.width(HousaveDimens.Space8))
                Text(
                    text = itemWithDetails.locationFullPath,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RestockShortcutCard(
    needRestockCount: Int,
    expiringSoonCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = HousaveTheme.semanticColors
    val hasAttention = needRestockCount > 0 || expiringSoonCount > 0
    val iconContainer = if (hasAttention) {
        semanticColors.warningContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val iconTint = if (hasAttention) {
        semanticColors.onWarningContainer
    } else {
        MaterialTheme.colorScheme.primary
    }

    val summaryText = when {
        needRestockCount > 0 && expiringSoonCount > 0 -> {
            stringResource(
                R.string.home_restock_summary_both,
                pluralStringResource(R.plurals.home_need_restock_count, needRestockCount, needRestockCount),
                pluralStringResource(R.plurals.home_expiring_count, expiringSoonCount, expiringSoonCount)
            )
        }
        needRestockCount > 0 -> {
            pluralStringResource(R.plurals.home_need_restock_count, needRestockCount, needRestockCount)
        }
        expiringSoonCount > 0 -> {
            pluralStringResource(R.plurals.home_expiring_count, expiringSoonCount, expiringSoonCount)
        }
        else -> stringResource(R.string.home_restock_card_all_clear)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(HousaveRadius.Card))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = HousaveDimens.MinTouchTarget)
                .padding(HousaveDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(HousaveDimens.SheetActionIconBoxSize)
                    .clip(RoundedCornerShape(HousaveRadius.Input))
                    .background(iconContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.ShoppingBag,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(HousaveDimens.Space20)
                )
            }

            Spacer(modifier = Modifier.width(HousaveDimens.Space12))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space2)
            ) {
                Text(
                    text = stringResource(R.string.home_restock_card_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasAttention) {
                        semanticColors.onWarningContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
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
private fun HomeLocationCard(
    location: Location,
    photoFile: File?,
    childLocationCount: Int,
    itemCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = LocationIconMapper.parseColor(
        colorHex = location.colorHex,
        fallback = MaterialTheme.colorScheme.primary
    )

    val subCountLabel = if (childLocationCount == 0) {
        stringResource(R.string.location_detail_sub_count_zero)
    } else {
        pluralStringResource(R.plurals.location_sub_count, childLocationCount, childLocationCount)
    }
    val itemCountLabel = if (itemCount == 0) {
        stringResource(R.string.location_detail_item_count_zero)
    } else {
        pluralStringResource(R.plurals.location_item_count, itemCount, itemCount)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(HousaveRadius.Card))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = HousaveDimens.MinTouchTarget)
                .padding(HousaveDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (photoFile != null) {
                AsyncImage(
                    model = photoFile,
                    contentDescription = stringResource(R.string.cd_location_cover_banner, location.name),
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
                        imageVector = LocationIconMapper.resolveIcon(location.iconName),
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
                    text = location.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$subCountLabel, $itemCountLabel",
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
private fun HomeSearchLocationRow(
    location: Location,
    photoFile: File?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = LocationIconMapper.parseColor(
        colorHex = location.colorHex,
        fallback = MaterialTheme.colorScheme.primary
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(HousaveRadius.Card))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = HousaveDimens.MinTouchTarget)
                .padding(HousaveDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (photoFile != null) {
                AsyncImage(
                    model = photoFile,
                    contentDescription = stringResource(R.string.cd_location_cover_banner, location.name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(HousaveRadius.SmallControl))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(HousaveRadius.SmallControl))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = LocationIconMapper.resolveIcon(location.iconName),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(HousaveDimens.Space20)
                    )
                }
            }

            Spacer(modifier = Modifier.width(HousaveDimens.Space12))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = location.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (location.depth == 0) {
                        locationTypeLabel(location.locationType)
                    } else {
                        location.fullPathName
                    },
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

@Preview(showBackground = true)
@Composable
private fun HomeScreenContentPreview() {
    val todayUtc = 1_775_001_600_000L
    val bedroom = Location(
        id = "loc-1",
        name = "Bedroom",
        locationType = LocationType.ROOM,
        depth = 0,
        pathIds = "/loc-1",
        fullPathName = "Bedroom",
        iconName = "bed",
        colorHex = "#4E342E",
        createdAt = todayUtc,
        updatedAt = todayUtc
    )
    val kitchen = Location(
        id = "loc-2",
        name = "Kitchen",
        locationType = LocationType.ROOM,
        depth = 0,
        pathIds = "/loc-2",
        fullPathName = "Kitchen",
        iconName = "kitchen",
        colorHex = "#B45309",
        createdAt = todayUtc,
        updatedAt = todayUtc
    )
    val passport = ItemWithDetails(
        item = Item(
            id = "itm-1",
            locationId = "loc-1",
            name = "Passport",
            isPinned = true,
            isConsumable = false,
            createdAt = todayUtc,
            updatedAt = todayUtc
        ),
        locationName = "Top Drawer",
        locationFullPath = "Bedroom > Work Desk > Top Drawer",
        locationPathIds = "/loc-1/d1",
        locationColorHex = "#4E342E",
        categoryName = "Documents"
    )
    val soap = ItemWithDetails(
        item = Item(
            id = "itm-2",
            locationId = "loc-2",
            name = "Dish Soap",
            quantity = 0,
            minQuantity = 1,
            unit = "bottle",
            isConsumable = true,
            expiryDate = todayUtc + (6L * ItemStatusEvaluator.MILLIS_PER_DAY),
            createdAt = todayUtc,
            updatedAt = todayUtc
        ),
        locationName = "Under Sink",
        locationFullPath = "Kitchen > Under Sink",
        locationPathIds = "/loc-2/c1",
        locationColorHex = "#B45309",
        categoryName = "Kitchen"
    )
    HousaveTheme {
        HomeScreenContent(
            uiState = HomeUiState(
                isLoading = false,
                selectedTab = HomeTab.STUFFS,
                pinnedItems = listOf(passport),
                rootLocations = listOf(
                    HomeRootLocationRow(bedroom, childLocationCount = 2, itemCount = 3),
                    HomeRootLocationRow(kitchen, childLocationCount = 1, itemCount = 1)
                ),
                allItems = listOf(passport, soap),
                needRestockCount = 1,
                expiringSoonCount = 1,
                todayUtcMidnightEpochMs = todayUtc
            ),
            resolvePhotoFile = { null },
            onAction = {},
            onLocationClick = {},
            onItemClick = {},
            onOpenRestock = {},
            onAddItemClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenEmptyPreview() {
    HousaveTheme {
        HomeScreenContent(
            uiState = HomeUiState(
                isLoading = false,
                selectedTab = HomeTab.STUFFS
            ),
            resolvePhotoFile = { null },
            onAction = {},
            onLocationClick = {},
            onItemClick = {},
            onOpenRestock = {},
            onAddItemClick = {}
        )
    }
}
