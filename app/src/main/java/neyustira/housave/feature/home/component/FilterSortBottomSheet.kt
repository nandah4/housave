package neyustira.housave.feature.home.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import neyustira.housave.R
import neyustira.housave.core.designsystem.component.HousaveOutlinedButton
import neyustira.housave.core.designsystem.component.HousavePrimaryButton
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.Category
import neyustira.housave.domain.model.ExpiryStatus
import neyustira.housave.domain.model.ItemFilter
import neyustira.housave.domain.model.ItemSort
import neyustira.housave.domain.model.StockStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSortBottomSheet(
    currentFilter: ItemFilter,
    categories: List<Category>,
    onApply: (ItemFilter) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
        FilterSortSheetContent(
            currentFilter = currentFilter,
            categories = categories,
            onApply = onApply
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterSortSheetContent(
    currentFilter: ItemFilter,
    categories: List<Category>,
    onApply: (ItemFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember(currentFilter) { mutableStateOf(currentFilter) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
            .padding(bottom = HousaveDimens.Space24)
    ) {
        Text(
            text = stringResource(R.string.filter_sheet_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space16))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space16)
        ) {
            // Sort Order
            FilterSection(title = stringResource(R.string.filter_section_sort)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8),
                    verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
                ) {
                    ItemSort.entries.forEach { sortOption ->
                        SelectableFilterChip(
                            label = sortOption.displayLabel(),
                            selected = draft.sort == sortOption,
                            onClick = { draft = draft.copy(sort = sortOption) }
                        )
                    }
                }
            }

            // Stock Status
            FilterSection(title = stringResource(R.string.filter_section_stock)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8),
                    verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
                ) {
                    StockStatus.entries.forEach { status ->
                        SelectableFilterChip(
                            label = status.displayLabel(),
                            selected = draft.stockStatus == status,
                            onClick = { draft = draft.copy(stockStatus = status) }
                        )
                    }
                }
            }

            // Expiry Status
            FilterSection(title = stringResource(R.string.filter_section_expiry)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8),
                    verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
                ) {
                    ExpiryStatus.entries.forEach { status ->
                        SelectableFilterChip(
                            label = status.displayLabel(),
                            selected = draft.expiryStatus == status,
                            onClick = { draft = draft.copy(expiryStatus = status) }
                        )
                    }
                }
            }

            // Consumables toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = HousaveDimens.MinTouchTarget)
                    .clip(RoundedCornerShape(HousaveRadius.SmallControl))
                    .toggleable(
                        value = draft.consumablesOnly,
                        role = Role.Switch,
                        onValueChange = { draft = draft.copy(consumablesOnly = it) }
                    )
                    .padding(vertical = HousaveDimens.Space4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.filter_consumables_only),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(
                    checked = draft.consumablesOnly,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            // Categories multi-select
            if (categories.isNotEmpty()) {
                FilterSection(title = stringResource(R.string.filter_section_categories)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
                    ) {
                        categories.forEach { category ->
                            val isSelected = category.id in draft.categoryIds
                            SelectableFilterChip(
                                label = category.name,
                                selected = isSelected,
                                onClick = {
                                    val updated = if (isSelected) {
                                        draft.categoryIds - category.id
                                    } else {
                                        draft.categoryIds + category.id
                                    }
                                    draft = draft.copy(categoryIds = updated)
                                }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(HousaveDimens.Space16))
        HorizontalDivider(
            thickness = HousaveDimens.BorderWidth,
            color = MaterialTheme.colorScheme.outlineVariant
        )
        Spacer(modifier = Modifier.height(HousaveDimens.Space12))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
        ) {
            HousaveOutlinedButton(
                text = stringResource(R.string.filter_reset),
                onClick = { draft = ItemFilter() },
                modifier = Modifier.weight(1f)
            )
            HousavePrimaryButton(
                text = stringResource(R.string.filter_apply),
                onClick = { onApply(draft) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FilterSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        content()
    }
}

@Composable
private fun SelectableFilterChip(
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
        modifier = Modifier.heightIn(min = HousaveDimens.MinTouchTarget)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = HousaveDimens.Space12,
                vertical = HousaveDimens.Space10
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1
            )
        }
    }
}

@Composable
fun ItemSort.displayLabel(): String = when (this) {
    ItemSort.RECENTLY_UPDATED -> stringResource(R.string.filter_sort_recent)
    ItemSort.NAME_ASC -> stringResource(R.string.filter_sort_name_asc)
    ItemSort.EXPIRY_SOONEST -> stringResource(R.string.filter_sort_expiry)
    ItemSort.QUANTITY_LOW_HIGH -> stringResource(R.string.filter_sort_qty)
}

@Composable
fun StockStatus.displayLabel(): String = when (this) {
    StockStatus.ALL -> stringResource(R.string.filter_stock_all)
    StockStatus.NEED_RESTOCK -> stringResource(R.string.filter_stock_need_restock)
    StockStatus.OUT_OF_STOCK -> stringResource(R.string.filter_stock_out)
    StockStatus.LOW_STOCK -> stringResource(R.string.filter_stock_low)
    StockStatus.IN_STOCK -> stringResource(R.string.filter_stock_in)
}

@Composable
fun ExpiryStatus.displayLabel(): String = when (this) {
    ExpiryStatus.ALL -> stringResource(R.string.filter_expiry_all)
    ExpiryStatus.EXPIRED -> stringResource(R.string.filter_expiry_expired)
    ExpiryStatus.EXPIRING_7_DAYS -> stringResource(R.string.filter_expiry_7d)
    ExpiryStatus.EXPIRING_30_DAYS -> stringResource(R.string.filter_expiry_30d)
    ExpiryStatus.NO_EXPIRY -> stringResource(R.string.filter_expiry_none)
}

@Preview(showBackground = true)
@Composable
private fun FilterSortSheetContentPreview() {
    val sampleCategories = listOf(
        Category(id = "c1", name = "Documents", createdAt = 0L, updatedAt = 0L),
        Category(id = "c2", name = "Electronics", createdAt = 0L, updatedAt = 0L),
        Category(id = "c3", name = "Medicine & First Aid", createdAt = 0L, updatedAt = 0L)
    )
    HousaveTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FilterSortSheetContent(
                currentFilter = ItemFilter(
                    categoryIds = setOf("c3"),
                    stockStatus = StockStatus.LOW_STOCK,
                    expiryStatus = ExpiryStatus.EXPIRING_30_DAYS,
                    sort = ItemSort.EXPIRY_SOONEST
                ),
                categories = sampleCategories,
                onApply = {}
            )
        }
    }
}
