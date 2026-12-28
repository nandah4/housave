package neyustira.housave.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.rounded.QrCodeScanner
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import neyustira.housave.R
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme

/**
 * Center (+) quick action sheet strictly scoped to Add Item and Scan QR per v1.0 flows.
 * New locations are created inside Location Picker so the logging path stays uncluttered.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionBottomSheet(
    onDismissRequest: () -> Unit,
    onAddItemClick: () -> Unit,
    onScanQrClick: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = HousaveRadius.Card,
            topEnd = HousaveRadius.Card
        ),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        QuickActionSheetContent(
            onAddItemClick = onAddItemClick,
            onScanQrClick = onScanQrClick
        )
    }
}

@Composable
internal fun QuickActionSheetContent(
    onAddItemClick: () -> Unit,
    onScanQrClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = HousaveDimens.ScreenHorizontalPadding,
                end = HousaveDimens.ScreenHorizontalPadding,
                bottom = HousaveDimens.Space24
            ),
        verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
    ) {
        Text(
            text = stringResource(R.string.quick_action_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        QuickActionRow(
            icon = Icons.Outlined.AddBox,
            title = stringResource(R.string.quick_action_add_item_title),
            description = stringResource(R.string.quick_action_add_item_desc),
            onClick = onAddItemClick
        )

        QuickActionRow(
            icon = Icons.Rounded.QrCodeScanner,
            title = stringResource(R.string.quick_action_scan_qr_title),
            description = stringResource(R.string.quick_action_scan_qr_desc),
            onClick = onScanQrClick
        )
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HousaveRadius.AccordionCard),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = HousaveDimens.BorderWidth,
            color = MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(HousaveDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(HousaveDimens.SheetActionIconBoxSize)
                    .clip(RoundedCornerShape(HousaveRadius.Thumbnail))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(HousaveDimens.Space24)
                )
            }

            Spacer(modifier = Modifier.width(HousaveDimens.Space12))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(HousaveDimens.Space2))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun QuickActionSheetContentPreview() {
    HousaveTheme {
        QuickActionSheetContent(
            onAddItemClick = {},
            onScanQrClick = {}
        )
    }
}
