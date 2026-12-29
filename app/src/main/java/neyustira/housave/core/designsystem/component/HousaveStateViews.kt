package neyustira.housave.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme

@Composable
fun HousaveLoadingState(
    message: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(HousaveDimens.Space24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(HousaveDimens.Space32)
        )
        Spacer(modifier = Modifier.height(HousaveDimens.Space12))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun HousaveEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    @DrawableRes illustrationRes: Int? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(HousaveDimens.Space24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (illustrationRes != null) {
            Image(
                painter = painterResource(illustrationRes),
                contentDescription = null,
                modifier = Modifier.size(HousaveDimens.EmptyStateIllustrationSize)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(HousaveDimens.StateIconBoxSize)
                    .clip(RoundedCornerShape(HousaveRadius.Card))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(HousaveDimens.Space24)
                )
            }
        }

        Spacer(modifier = Modifier.height(HousaveDimens.Space16))

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space6))

        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(HousaveDimens.Space20))
            HousavePrimaryButton(
                text = actionLabel,
                onClick = onAction
            )
        }
    }
}

@Composable
fun HousaveErrorState(
    title: String,
    description: String,
    retryLabel: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = HousaveTheme.semanticColors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(HousaveDimens.Space24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(HousaveDimens.StateIconBoxSize)
                .clip(RoundedCornerShape(HousaveRadius.Card))
                .background(semanticColors.dangerContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = semanticColors.onDangerContainer,
                modifier = Modifier.size(HousaveDimens.Space24)
            )
        }

        Spacer(modifier = Modifier.height(HousaveDimens.Space16))

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space6))

        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space20))

        HousaveOutlinedButton(
            text = retryLabel,
            onClick = onRetry
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HousaveLoadingStatePreview() {
    HousaveTheme {
        HousaveLoadingState(message = "Loading saved items...")
    }
}

@Preview(showBackground = true)
@Composable
private fun HousaveEmptyStatePreview() {
    HousaveTheme {
        HousaveEmptyState(
            icon = Icons.Outlined.Inventory2,
            title = "No items logged yet",
            description = "Tap Add Item to save your first item with its location.",
            actionLabel = "Add Item",
            onAction = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HousaveErrorStatePreview() {
    HousaveTheme {
        HousaveErrorState(
            title = "Could not load items",
            description = "Reading from local storage failed. Try again.",
            retryLabel = "Try Again",
            onRetry = {}
        )
    }
}
