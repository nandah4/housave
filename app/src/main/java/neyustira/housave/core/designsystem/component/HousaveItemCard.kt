package neyustira.housave.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import coil3.compose.AsyncImage
import neyustira.housave.R
import neyustira.housave.core.common.DateFormatter
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.ExpiryState
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemStatusEvaluator
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.StockState
import java.io.File

data class ItemStatusBadgeData(
    val label: String,
    val tone: HousaveStatusTone
)

/**
 * Shared stock badge resolver backed by [ItemStatusEvaluator] so Home, Restock,
 * Location Detail, and Item Detail display identical stock wording and tones.
 */
@Composable
fun resolveItemStockBadge(
    item: Item,
    compactCount: Boolean = false
): ItemStatusBadgeData? {
    val state = ItemStatusEvaluator.evaluateStock(item)
    return when (state) {
        StockState.NOT_TRACKED -> null
        StockState.OUT_OF_STOCK -> ItemStatusBadgeData(
            label = stringResource(
                if (compactCount) R.string.item_status_out_of_stock_short
                else R.string.item_detail_status_out_of_stock
            ),
            tone = HousaveStatusTone.Danger
        )
        StockState.LOW_STOCK -> ItemStatusBadgeData(
            label = if (compactCount) {
                stringResource(R.string.item_status_low_qty_format, item.quantity)
            } else {
                stringResource(R.string.item_detail_status_low_stock)
            },
            tone = HousaveStatusTone.Warning
        )
        StockState.IN_STOCK -> ItemStatusBadgeData(
            label = if (compactCount && !item.unit.isNullOrBlank()) {
                stringResource(R.string.item_status_qty_format, item.quantity, item.unit.trim())
            } else if (compactCount) {
                item.quantity.toString()
            } else {
                stringResource(R.string.item_detail_status_in_stock)
            },
            tone = HousaveStatusTone.Success
        )
    }
}

/**
 * Shared expiry badge resolver operating on UTC midnight epochs so Material 3 DatePicker
 * dates never shift across timezones.
 */
@Composable
fun resolveItemExpiryBadge(
    expiryDateUtcEpochMs: Long?,
    todayUtcMidnightEpochMs: Long = DateFormatter.todayUtcMidnightEpochMs(),
    compact: Boolean = false
): ItemStatusBadgeData? {
    val eval = ItemStatusEvaluator.evaluateExpiry(expiryDateUtcEpochMs, todayUtcMidnightEpochMs)
    val days = eval.daysRemaining?.toInt() ?: return null
    return when (eval.state) {
        ExpiryState.EXPIRED -> ItemStatusBadgeData(
            label = stringResource(R.string.item_detail_status_expired),
            tone = HousaveStatusTone.Danger
        )
        ExpiryState.EXPIRES_TODAY -> ItemStatusBadgeData(
            label = stringResource(R.string.item_detail_status_expires_today),
            tone = HousaveStatusTone.Danger
        )
        ExpiryState.EXPIRING_SOON_7D -> ItemStatusBadgeData(
            label = stringResource(
                if (compact) R.string.item_status_expires_in_short
                else R.string.item_detail_status_expires_in,
                days
            ),
            tone = HousaveStatusTone.Warning
        )
        ExpiryState.EXPIRING_SOON_30D -> ItemStatusBadgeData(
            label = stringResource(
                if (compact) R.string.item_status_expires_in_short
                else R.string.item_detail_status_expires_in,
                days
            ),
            tone = HousaveStatusTone.Warning
        )
        ExpiryState.NONE,
        ExpiryState.SAFE -> null
    }
}

/**
 * Reusable household item card matching Housave Design System Section 5.4.
 * Renders a 56dp thumbnail, item name, location breadcrumb, category pill,
 * honest stock/expiry status badge, optional Move action, and inline QuantityStepper
 * for consumable items.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HousaveItemCard(
    itemWithDetails: ItemWithDetails,
    photoFile: File?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    todayUtcMidnightEpochMs: Long = DateFormatter.todayUtcMidnightEpochMs(),
    preferExpiryBadge: Boolean = false,
    onMoveClick: (() -> Unit)? = null,
    onQuantityChange: ((Int) -> Unit)? = null
) {
    val item = itemWithDetails.item
    val stockBadge = resolveItemStockBadge(item = item, compactCount = true)
    val expiryBadge = resolveItemExpiryBadge(
        expiryDateUtcEpochMs = item.expiryDate,
        todayUtcMidnightEpochMs = todayUtcMidnightEpochMs,
        compact = true
    )

    val stockState = ItemStatusEvaluator.evaluateStock(item)
    val primaryBadge: ItemStatusBadgeData?
    val secondaryBadge: ItemStatusBadgeData?
    when {
        preferExpiryBadge && expiryBadge != null -> {
            primaryBadge = expiryBadge
            secondaryBadge = when (stockState) {
                StockState.OUT_OF_STOCK,
                StockState.LOW_STOCK -> stockBadge
                StockState.IN_STOCK -> if (onQuantityChange == null) stockBadge else null
                StockState.NOT_TRACKED -> null
            }
        }
        expiryBadge != null && stockState != StockState.OUT_OF_STOCK -> {
            primaryBadge = expiryBadge
            secondaryBadge = when (stockState) {
                StockState.LOW_STOCK -> stockBadge
                StockState.IN_STOCK -> if (onQuantityChange == null) stockBadge else null
                StockState.OUT_OF_STOCK,
                StockState.NOT_TRACKED -> null
            }
        }
        stockBadge != null -> {
            primaryBadge = stockBadge
            secondaryBadge = expiryBadge
        }
        else -> {
            primaryBadge = expiryBadge
            secondaryBadge = null
        }
    }

    val showStepper = item.isConsumable && onQuantityChange != null
    val showFooter = onMoveClick != null || showStepper

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(HousaveRadius.Card))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = HousaveDimens.BorderWidth,
            color = MaterialTheme.colorScheme.outline
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(HousaveDimens.CardPadding),
                verticalAlignment = Alignment.Top
            ) {
                if (photoFile != null) {
                    AsyncImage(
                        model = photoFile,
                        contentDescription = stringResource(R.string.cd_item_thumbnail, item.name),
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
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(HousaveDimens.Space24)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(HousaveDimens.Space12))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space4)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        if (primaryBadge != null) {
                            HousaveStatusBadge(
                                label = primaryBadge.label,
                                tone = primaryBadge.tone
                            )
                        }
                    }

                    Text(
                        text = itemWithDetails.locationFullPath,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!itemWithDetails.categoryName.isNullOrBlank() || secondaryBadge != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space6),
                            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space4),
                            modifier = Modifier.padding(top = HousaveDimens.Space2)
                        ) {
                            if (!itemWithDetails.categoryName.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(HousaveRadius.SmallControl),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = itemWithDetails.categoryName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(
                                            horizontal = HousaveDimens.Space8,
                                            vertical = HousaveDimens.Space4
                                        )
                                    )
                                }
                            }
                            if (secondaryBadge != null) {
                                HousaveStatusBadge(
                                    label = secondaryBadge.label,
                                    tone = secondaryBadge.tone
                                )
                            }
                        }
                    }
                }
            }

            if (showFooter) {
                HorizontalDivider(
                    thickness = HousaveDimens.BorderWidth,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = HousaveDimens.CardPadding,
                            vertical = HousaveDimens.Space8
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (onMoveClick != null) {
                        HousaveCompactOutlinedButton(
                            text = stringResource(R.string.item_card_move),
                            onClick = onMoveClick,
                            leadingIcon = Icons.AutoMirrored.Outlined.DriveFileMove
                        )
                    } else {
                        Spacer(modifier = Modifier.width(HousaveDimens.Space4))
                    }

                    if (item.isConsumable) {
                        onQuantityChange?.let { handler ->
                            QuantityStepper(
                                quantity = item.quantity,
                                unit = item.unit,
                                onQuantityChange = handler
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HousaveItemCardPreview() {
    val todayUtc = 1_775_001_600_000L // Deterministic preview anchor (2026-04-01 UTC)
    val permanentItem = ItemWithDetails(
        item = Item(
            id = "prev-1",
            locationId = "loc-1",
            name = "Passport",
            isConsumable = false,
            createdAt = todayUtc,
            updatedAt = todayUtc
        ),
        locationName = "Top Drawer",
        locationFullPath = "Bedroom > Work Desk > Top Drawer",
        locationPathIds = "/r1/f1/d1",
        categoryName = "Documents"
    )
    val inStockConsumable = ItemWithDetails(
        item = Item(
            id = "prev-2",
            locationId = "loc-2",
            name = "AA Batteries",
            quantity = 12,
            minQuantity = 4,
            unit = "pcs",
            isConsumable = true,
            createdAt = todayUtc,
            updatedAt = todayUtc
        ),
        locationName = "Utility Box",
        locationFullPath = "Living Room > TV Cabinet > Utility Box",
        locationPathIds = "/r2/f2/b1",
        categoryName = "Electronics"
    )
    val outOfStockItem = ItemWithDetails(
        item = Item(
            id = "prev-3",
            locationId = "loc-3",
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
        locationPathIds = "/r3/c1",
        categoryName = "Kitchen"
    )
    val expiringItem = ItemWithDetails(
        item = Item(
            id = "prev-4",
            locationId = "loc-4",
            name = "Ibuprofen 200mg",
            quantity = 2,
            minQuantity = 1,
            unit = "pack",
            isConsumable = true,
            expiryDate = todayUtc + (5L * ItemStatusEvaluator.MILLIS_PER_DAY),
            createdAt = todayUtc,
            updatedAt = todayUtc
        ),
        locationName = "First Aid Box",
        locationFullPath = "Bathroom > Cabinet > First Aid Box",
        locationPathIds = "/r4/c2",
        categoryName = "Medicine & First Aid"
    )

    HousaveTheme {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(HousaveDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.CardGap)
        ) {
            HousaveItemCard(
                itemWithDetails = permanentItem,
                photoFile = null,
                todayUtcMidnightEpochMs = todayUtc,
                onClick = {},
                onMoveClick = {}
            )
            HousaveItemCard(
                itemWithDetails = inStockConsumable,
                photoFile = null,
                todayUtcMidnightEpochMs = todayUtc,
                onClick = {},
                onMoveClick = {},
                onQuantityChange = {}
            )
            HousaveItemCard(
                itemWithDetails = outOfStockItem,
                photoFile = null,
                todayUtcMidnightEpochMs = todayUtc,
                onClick = {},
                onMoveClick = {},
                onQuantityChange = {}
            )
            HousaveItemCard(
                itemWithDetails = expiringItem,
                photoFile = null,
                todayUtcMidnightEpochMs = todayUtc,
                onClick = {},
                onMoveClick = {},
                onQuantityChange = {}
            )
        }
    }
}
