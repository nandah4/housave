package neyustira.housave.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme

/**
 * Signature 3dp vertical accent bar beside a location breadcrumb.
 * This motif intentionally marks active or recorded storage paths so users
 * scanning item details or movement history can spot where an item lives.
 */
@Composable
fun LocationAccentBlock(
    pathText: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        Box(
            modifier = Modifier
                .width(HousaveDimens.LocationAccentWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(HousaveRadius.SmallControl))
                .background(accentColor)
        )

        Spacer(modifier = Modifier.width(HousaveDimens.Space10))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space2)
        ) {
            Text(
                text = pathText,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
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
    }
}

@Preview(showBackground = true)
@Composable
private fun LocationAccentBlockPreview() {
    HousaveTheme {
        Column(
            modifier = Modifier.padding(HousaveDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
        ) {
            LocationAccentBlock(
                pathText = "Bedroom > Work Desk > Top Drawer",
                subtitle = "Current location"
            )
            LocationAccentBlock(
                pathText = "Living Room > TV Cabinet > Left Box",
                subtitle = "Previous location",
                accentColor = MaterialTheme.colorScheme.outline
            )
        }
    }
}
