package neyustira.housave.feature.location.component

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
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import neyustira.housave.R
import neyustira.housave.core.designsystem.component.HousaveCompactOutlinedButton
import neyustira.housave.core.designsystem.component.HousaveEmptyState
import neyustira.housave.core.designsystem.component.HousaveErrorState
import neyustira.housave.core.designsystem.component.HousaveLoadingState
import neyustira.housave.core.designsystem.component.HousaveOutlinedButton
import neyustira.housave.core.designsystem.component.HousavePrimaryButton
import neyustira.housave.core.designsystem.component.HousaveTextField
import neyustira.housave.core.designsystem.component.LocationIconMapper
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType
import neyustira.housave.domain.usecase.LocationTreeHelper
import java.io.File

/**
 * Reusable Hilt-backed location picker sheet supporting drill-down browsing,
 * real-time search, scoped location creation (PRD FR-04), and optional QR jump.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerBottomSheet(
    onDismissRequest: () -> Unit,
    onLocationSelected: (Location?) -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.location_picker_title),
    allowRootSelection: Boolean = false,
    excludeSubtreePath: String? = null,
    initialParentId: String? = null,
    onScanQrClick: (() -> Unit)? = null,
    viewModel: LocationPickerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is LocationPickerUiEvent.LocationCreatedAndSelected -> {
                    onLocationSelected(event.location)
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(
            topStart = HousaveRadius.SegmentedTrack,
            topEnd = HousaveRadius.SegmentedTrack
        ),
        modifier = modifier
    ) {
        LocationPickerSheetContent(
            title = title,
            allLocations = uiState.allLocations,
            isLoading = uiState.isLoading,
            hasError = uiState.hasError,
            allowRootSelection = allowRootSelection,
            excludeSubtreePath = excludeSubtreePath,
            initialParentId = initialParentId,
            onRetry = { viewModel.onAction(LocationPickerAction.Retry) },
            onLocationSelected = onLocationSelected,
            onAddNewLocationClick = { currentParent ->
                viewModel.onAction(LocationPickerAction.OpenCreateLocation(currentParent))
            },
            onScanQrClick = onScanQrClick
        )
    }

    val editorState = uiState.editorState
    if (editorState != null) {
        AddEditLocationModal(
            state = editorState,
            allLocations = uiState.allLocations,
            resolvePhotoFile = viewModel::resolvePhotoFile,
            onAction = { action -> viewModel.onAction(LocationPickerAction.EditorAction(action)) }
        )
    }
}

/**
 * Stateless picker content shared by the Hilt-backed sheet and inline parent pickers
 * (such as inside `AddEditLocationModal`) to avoid duplicating tree browsing and search UI.
 */
@Composable
fun LocationPickerSheetContent(
    title: String,
    allLocations: List<Location>,
    isLoading: Boolean,
    hasError: Boolean,
    allowRootSelection: Boolean,
    excludeSubtreePath: String?,
    onRetry: () -> Unit,
    onLocationSelected: (Location?) -> Unit,
    modifier: Modifier = Modifier,
    initialParentId: String? = null,
    onAddNewLocationClick: ((Location?) -> Unit)? = null,
    onScanQrClick: (() -> Unit)? = null
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var currentParentId by rememberSaveable(initialParentId) { mutableStateOf(initialParentId) }

    val locationsById = remember(allLocations) { allLocations.associateBy { it.id } }
    val currentParent = currentParentId?.let { locationsById[it] }

    val breadcrumbNodes = remember(currentParent, locationsById) {
        buildBreadcrumbNodes(currentParent, locationsById)
    }

    val childCountMap = remember(allLocations) {
        allLocations.groupingBy { it.parentId }.eachCount()
    }

    val trimmedQuery = searchQuery.trim()
    val isSearching = trimmedQuery.isNotEmpty()

    val displayedLocations = remember(allLocations, currentParentId, trimmedQuery, isSearching) {
        if (isSearching) {
            allLocations.filter { loc ->
                loc.name.contains(trimmedQuery, ignoreCase = true) ||
                    loc.fullPathName.contains(trimmedQuery, ignoreCase = true)
            }
        } else {
            allLocations.filter { it.parentId == currentParentId }
        }
    }

    val currentParentBlocked = currentParent != null &&
        excludeSubtreePath != null &&
        LocationTreeHelper.isInsideSubtree(currentParent.pathIds, excludeSubtreePath)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 560.dp)
            .padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
            .padding(bottom = HousaveDimens.Space24)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onScanQrClick != null) {
                Spacer(modifier = Modifier.width(HousaveDimens.Space8))
                HousaveCompactOutlinedButton(
                    text = stringResource(R.string.location_picker_scan_qr),
                    onClick = onScanQrClick,
                    leadingIcon = Icons.Rounded.QrCodeScanner
                )
            }
        }

        Spacer(modifier = Modifier.height(HousaveDimens.Space12))

        HousaveTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = stringResource(R.string.location_picker_search_label),
            placeholder = stringResource(R.string.location_picker_search_placeholder),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.size(HousaveDimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                null
            }
        )

        if (!isSearching) {
            Spacer(modifier = Modifier.height(HousaveDimens.Space10))
            BreadcrumbStrip(
                nodes = breadcrumbNodes,
                onNodeClick = { clicked -> currentParentId = clicked?.id }
            )
        }

        Spacer(modifier = Modifier.height(HousaveDimens.Space8))

        if (allowRootSelection && !isSearching && currentParentId == null) {
            RootSelectionRow(onClick = { onLocationSelected(null) })
            Spacer(modifier = Modifier.height(HousaveDimens.Space8))
        }

        if (!isSearching && currentParent != null && !currentParentBlocked) {
            HousavePrimaryButton(
                text = stringResource(R.string.location_picker_select_current, currentParent.name),
                onClick = { onLocationSelected(currentParent) }
            )
            Spacer(modifier = Modifier.height(HousaveDimens.Space8))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
        ) {
            when {
                isLoading -> {
                    HousaveLoadingState(
                        message = stringResource(R.string.location_picker_loading)
                    )
                }

                hasError -> {
                    HousaveErrorState(
                        title = stringResource(R.string.location_picker_error_title),
                        description = stringResource(R.string.location_picker_error_desc),
                        retryLabel = stringResource(R.string.location_picker_retry),
                        onRetry = onRetry
                    )
                }

                displayedLocations.isEmpty() -> {
                    HousaveEmptyState(
                        icon = if (isSearching) Icons.Outlined.SearchOff else Icons.Rounded.FolderOpen,
                        title = stringResource(
                            if (isSearching) {
                                R.string.location_picker_empty_search_title
                            } else {
                                R.string.location_picker_empty_title
                            }
                        ),
                        description = stringResource(
                            if (isSearching) {
                                R.string.location_picker_empty_search_desc
                            } else {
                                R.string.location_picker_empty_desc
                            }
                        ),
                        illustrationRes = if (isSearching) {
                            R.drawable.ill_empty_search
                        } else {
                            R.drawable.ill_empty_locations
                        }
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = HousaveDimens.Space4),
                        verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
                    ) {
                        items(
                            items = displayedLocations,
                            key = { it.id }
                        ) { location ->
                            val isBlocked = excludeSubtreePath != null &&
                                LocationTreeHelper.isInsideSubtree(location.pathIds, excludeSubtreePath)
                            val childCount = childCountMap[location.id] ?: 0
                            LocationPickerRow(
                                location = location,
                                childCount = childCount,
                                showFullPath = isSearching,
                                isBlocked = isBlocked,
                                onSelect = { onLocationSelected(location) },
                                onDrillDown = if (childCount > 0 && !isBlocked) {
                                    {
                                        searchQuery = ""
                                        currentParentId = location.id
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

        if (onAddNewLocationClick != null) {
            Spacer(modifier = Modifier.height(HousaveDimens.Space12))
            HorizontalDivider(
                thickness = HousaveDimens.BorderWidth,
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Spacer(modifier = Modifier.height(HousaveDimens.Space12))
            HousaveOutlinedButton(
                text = stringResource(R.string.location_picker_add_new),
                onClick = { onAddNewLocationClick(currentParent) },
                leadingIcon = Icons.Rounded.Add
            )
        }
    }
}

@Composable
private fun BreadcrumbStrip(
    nodes: List<Location>,
    onNodeClick: (Location?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space4)
    ) {
        BreadcrumbChip(
            label = stringResource(R.string.location_picker_all_rooms),
            selected = nodes.isEmpty(),
            onClick = { onNodeClick(null) }
        )
        nodes.forEachIndexed { index, node ->
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(HousaveDimens.Space16)
            )
            BreadcrumbChip(
                label = node.name,
                selected = index == nodes.lastIndex,
                onClick = { onNodeClick(node) }
            )
        }
    }
}

@Composable
private fun BreadcrumbChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(HousaveRadius.SmallControl),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        modifier = Modifier.heightIn(min = HousaveDimens.MinTouchTarget)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = HousaveDimens.Space12)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RootSelectionRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(HousaveRadius.Input),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.primary),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = HousaveDimens.MinTouchTarget)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = HousaveDimens.Space12,
                vertical = HousaveDimens.Space10
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Home,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(HousaveDimens.Space20)
            )
            Spacer(modifier = Modifier.width(HousaveDimens.Space10))
            Text(
                text = stringResource(R.string.location_picker_root_option),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LocationPickerRow(
    location: Location,
    childCount: Int,
    showFullPath: Boolean,
    isBlocked: Boolean,
    onSelect: () -> Unit,
    onDrillDown: (() -> Unit)?
) {
    val accentColor = LocationIconMapper.parseColor(
        colorHex = location.colorHex,
        fallback = MaterialTheme.colorScheme.primary
    )
    Surface(
        shape = RoundedCornerShape(HousaveRadius.Input),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isBlocked) 0.55f else 1f)
            .clip(RoundedCornerShape(HousaveRadius.Input))
            .clickable(enabled = !isBlocked, onClick = onSelect)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = HousaveDimens.MinTouchTarget)
                .padding(
                    start = HousaveDimens.Space12,
                    end = if (onDrillDown != null) HousaveDimens.Space4 else HousaveDimens.Space12,
                    top = HousaveDimens.Space10,
                    bottom = HousaveDimens.Space10
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(HousaveDimens.Space32)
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

            Spacer(modifier = Modifier.width(HousaveDimens.Space12))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = location.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    isBlocked -> stringResource(R.string.location_picker_blocked_subtree)
                    showFullPath -> location.fullPathName
                    childCount > 0 -> pluralStringResource(
                        R.plurals.location_sub_count,
                        childCount,
                        childCount
                    )
                    else -> null
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onDrillDown != null) {
                IconButton(
                    onClick = onDrillDown,
                    modifier = Modifier.size(HousaveDimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(
                            R.string.cd_open_sublocations,
                            location.name
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun buildBreadcrumbNodes(
    currentParent: Location?,
    locationsById: Map<String, Location>
): List<Location> {
    if (currentParent == null) return emptyList()
    val result = mutableListOf<Location>()
    var cursor: Location? = currentParent
    val visited = mutableSetOf<String>()
    // Guard against malformed imported data forming an endless parent loop.
    while (cursor != null && visited.add(cursor.id)) {
        result.add(cursor)
        cursor = cursor.parentId?.let { locationsById[it] }
    }
    return result.asReversed()
}

@Preview(showBackground = true)
@Composable
private fun LocationPickerSheetContentPreview() {
    val bedroom = Location(
        id = "loc-1",
        name = "Bedroom",
        locationType = LocationType.ROOM,
        depth = 0,
        pathIds = "/loc-1",
        fullPathName = "Bedroom",
        iconName = "bed",
        colorHex = "#4E342E",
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
    val kitchen = Location(
        id = "loc-3",
        name = "Kitchen",
        locationType = LocationType.ROOM,
        depth = 0,
        pathIds = "/loc-3",
        fullPathName = "Kitchen",
        iconName = "kitchen",
        colorHex = "#B45309",
        createdAt = 0L,
        updatedAt = 0L
    )
    HousaveTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            LocationPickerSheetContent(
                title = "Choose Location",
                allLocations = listOf(bedroom, desk, kitchen),
                isLoading = false,
                hasError = false,
                allowRootSelection = false,
                excludeSubtreePath = null,
                onRetry = {},
                onLocationSelected = {},
                onAddNewLocationClick = {},
                onScanQrClick = {}
            )
        }
    }
}
