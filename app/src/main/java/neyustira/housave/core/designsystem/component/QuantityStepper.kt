package neyustira.housave.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import neyustira.housave.R
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme

/**
 * Minimal inline quantity stepper (`- | qty | +`) bordered with subtle 1dp outline.
 * Visual buttons remain compact while guaranteeing at least 48dp hit targets for thumb input.
 */
@Composable
fun QuantityStepper(
    quantity: Int,
    onQuantityChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    unit: String? = null,
    minValue: Int = 0,
    enabled: Boolean = true
) {
    val canDecrease = enabled && quantity > minValue
    val canIncrease = enabled

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(HousaveRadius.SmallControl),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = HousaveDimens.BorderWidth,
            color = MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onQuantityChange((quantity - 1).coerceAtLeast(minValue)) },
                enabled = canDecrease,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(HousaveDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = stringResource(R.string.cd_decrease_quantity),
                    tint = if (canDecrease) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        HousaveTheme.semanticColors.textMuted
                    },
                    modifier = Modifier.size(HousaveDimens.Space16)
                )
            }

            VerticalDivider(
                modifier = Modifier.fillMaxHeight(),
                thickness = HousaveDimens.BorderWidth,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Box(
                modifier = Modifier
                    .widthIn(min = 44.dp)
                    .padding(horizontal = HousaveDimens.Space10),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space4)
                ) {
                    Text(
                        text = quantity.toString(),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    if (!unit.isNullOrBlank()) {
                        Text(
                            text = unit.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            VerticalDivider(
                modifier = Modifier.fillMaxHeight(),
                thickness = HousaveDimens.BorderWidth,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            IconButton(
                onClick = { onQuantityChange(quantity + 1) },
                enabled = canIncrease,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(HousaveDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_increase_quantity),
                    tint = if (canIncrease) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        HousaveTheme.semanticColors.textMuted
                    },
                    modifier = Modifier.size(HousaveDimens.Space16)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun QuantityStepperPreview() {
    HousaveTheme {
        Column(
            modifier = Modifier.padding(HousaveDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
        ) {
            QuantityStepper(
                quantity = 4,
                unit = "pcs",
                onQuantityChange = {}
            )
            QuantityStepper(
                quantity = 0,
                onQuantityChange = {}
            )
        }
    }
}
