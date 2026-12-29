package neyustira.housave.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme

/**
 * Compact rounded segmented control for toggling peer views such as Locations vs Stuffs.
 * Draws a sleek 36dp thumb inside a 42dp track while preserving a 48dp vertical touch target
 * and Role.Tab accessibility semantics.
 */
@Composable
fun HousaveSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onOptionSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return

    val trackShape = RoundedCornerShape(HousaveRadius.SegmentedTrack)
    val thumbShape = RoundedCornerShape(HousaveRadius.SegmentedThumb)
    val trackHeight = HousaveDimens.SegmentedTabHeight + (HousaveDimens.SegmentedTrackPadding * 2)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = HousaveDimens.MinTouchTarget),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(trackShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .padding(horizontal = HousaveDimens.SegmentedTrackPadding),
            horizontalArrangement = Arrangement.spacedBy(HousaveDimens.SegmentedTrackPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = HousaveDimens.MinTouchTarget)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onOptionSelected(index) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HousaveDimens.SegmentedTabHeight)
                            .clip(thumbShape)
                            .indication(
                                interactionSource = interactionSource,
                                indication = ripple()
                            ),
                        shape = thumbShape,
                        color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                        shadowElevation = if (isSelected) 1.dp else 0.dp
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = HousaveDimens.Space12)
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
    }
}

@Preview(showBackground = true)
@Composable
private fun HousaveSegmentedControlPreview() {
    HousaveTheme {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(HousaveDimens.Space16),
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
