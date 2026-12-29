package neyustira.housave.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import neyustira.housave.R
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme

/**
 * Expandable white card used for optional item attributes (Additional),
 * current location context, and movement history.
 */
@Composable
fun CollapsibleAccordionCard(
    title: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "accordionChevronRotation"
    )
    val cardShape = RoundedCornerShape(HousaveRadius.AccordionCard)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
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
                    .heightIn(min = HousaveDimens.MinTouchTarget)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(
                            if (expanded) R.string.cd_collapse_section else R.string.cd_expand_section
                        ),
                        onClick = onToggleExpand
                    )
                    .padding(
                        horizontal = HousaveDimens.CardPadding,
                        vertical = HousaveDimens.Space8
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null) {
                    Box(
                        modifier = Modifier
                            .size(HousaveDimens.AccordionIconBoxSize)
                            .clip(RoundedCornerShape(HousaveRadius.SmallControl))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(HousaveDimens.Space16)
                        )
                    }
                    Spacer(modifier = Modifier.width(HousaveDimens.Space10))
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                    TextButton(
                        onClick = onActionClick,
                        modifier = Modifier.heightIn(min = HousaveDimens.MinTouchTarget)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(HousaveDimens.Space20)
                        .rotate(chevronRotation)
                )
            }

            // Animate height changes only on explicit user tap to avoid jarring jumps in forms.
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        thickness = HousaveDimens.BorderWidth,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(HousaveDimens.CardPadding),
                        verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space12),
                        content = content
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CollapsibleAccordionCardPreview() {
    HousaveTheme {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(HousaveDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
        ) {
            CollapsibleAccordionCard(
                title = "Additional",
                leadingIcon = Icons.Rounded.Tune,
                expanded = false,
                onToggleExpand = {},
                content = {}
            )
            CollapsibleAccordionCard(
                title = "Current Location",
                leadingIcon = Icons.Rounded.Tune,
                actionLabel = "Edit",
                onActionClick = {},
                expanded = true,
                onToggleExpand = {}
            ) {
                LocationAccentBlock(
                    pathText = "Bedroom > Desk > Top Drawer"
                )
            }
        }
    }
}
