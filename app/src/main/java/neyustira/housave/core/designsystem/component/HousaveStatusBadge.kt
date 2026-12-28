package neyustira.housave.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme

enum class HousaveStatusTone {
    Success,
    Warning,
    Danger,
    Info
}

/**
 * Static status dot paired with accessible text for real stock or expiry states.
 * Avoids color-only meaning and uses darkened foreground hues for WCAG AA readability.
 */
@Composable
fun HousaveStatusBadge(
    label: String,
    tone: HousaveStatusTone,
    modifier: Modifier = Modifier,
    filled: Boolean = true
) {
    val semanticColors = HousaveTheme.semanticColors
    val dotColor: Color
    val containerColor: Color
    val textColor: Color

    when (tone) {
        HousaveStatusTone.Success -> {
            dotColor = semanticColors.success
            containerColor = semanticColors.successContainer
            textColor = semanticColors.onSuccessContainer
        }
        HousaveStatusTone.Warning -> {
            dotColor = semanticColors.warning
            containerColor = semanticColors.warningContainer
            textColor = semanticColors.onWarningContainer
        }
        HousaveStatusTone.Danger -> {
            dotColor = semanticColors.danger
            containerColor = semanticColors.dangerContainer
            textColor = semanticColors.onDangerContainer
        }
        HousaveStatusTone.Info -> {
            dotColor = semanticColors.info
            containerColor = semanticColors.infoContainer
            textColor = semanticColors.onInfoContainer
        }
    }

    val containerModifier = if (filled) {
        modifier
            .clip(RoundedCornerShape(HousaveRadius.SmallControl))
            .background(containerColor)
            .padding(
                horizontal = HousaveDimens.Space8,
                vertical = HousaveDimens.Space4
            )
    } else {
        modifier
    }

    Row(
        modifier = containerModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(HousaveDimens.StatusDotSize)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(HousaveDimens.Space6))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HousaveStatusBadgePreview() {
    HousaveTheme {
        Column(
            modifier = Modifier.padding(HousaveDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)) {
                HousaveStatusBadge(label = "12 pcs", tone = HousaveStatusTone.Success)
                HousaveStatusBadge(label = "Expiring in 7d", tone = HousaveStatusTone.Warning)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)) {
                HousaveStatusBadge(label = "Out of stock", tone = HousaveStatusTone.Danger)
                HousaveStatusBadge(label = "QR verified", tone = HousaveStatusTone.Info)
            }
            HousaveStatusBadge(
                label = "5 pcs",
                tone = HousaveStatusTone.Success,
                filled = false
            )
        }
    }
}
