package neyustira.housave.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme

/**
 * Pill-shaped segmented switch for toggling peer views such as Locations vs Stuffs.
 * Only the active thumb uses a light 1dp elevation to clearly separate the selected tab
 * from the flat warm-neutral track.
 */
@Composable
fun HousaveSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onOptionSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup()
            .clip(RoundedCornerShape(HousaveRadius.SegmentedTrack))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(HousaveDimens.Space4),
        horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            val thumbShape = RoundedCornerShape(HousaveRadius.SegmentedThumb)

            Surface(
                selected = isSelected,
                onClick = { onOptionSelected(index) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = HousaveDimens.MinTouchTarget)
                    .semantics { role = Role.Tab },
                shape = thumbShape,
                color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                shadowElevation = if (isSelected) 1.dp else 0.dp
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(
                        horizontal = HousaveDimens.Space12,
                        vertical = HousaveDimens.Space8
                    )
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HousaveSegmentedControlPreview() {
    HousaveTheme {
        Column(
            modifier = Modifier.padding(HousaveDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
        ) {
            HousaveSegmentedControl(
                options = listOf("Locations", "Stuffs"),
                selectedIndex = 0,
                onOptionSelected = {}
            )
            HousaveSegmentedControl(
                options = listOf("Sub-Locations", "Stuffs", "History"),
                selectedIndex = 1,
                onOptionSelected = {}
            )
        }
    }
}
