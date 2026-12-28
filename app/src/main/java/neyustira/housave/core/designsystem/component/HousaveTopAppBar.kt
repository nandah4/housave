package neyustira.housave.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import neyustira.housave.R
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveTheme

/**
 * Standard 56dp Housave top app bar with a flat white surface and 1dp subtle
 * bottom divider instead of elevation shadows.
 */
@Composable
fun HousaveTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
    applyStatusBarPadding: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HousaveDimens.TopBarHeight)
                    .padding(
                        start = if (onBackClick != null) HousaveDimens.Space4 else HousaveDimens.ScreenHorizontalPadding,
                        end = HousaveDimens.Space8
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBackClick != null) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.size(HousaveDimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.width(HousaveDimens.Space4))
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }

            HorizontalDivider(
                thickness = HousaveDimens.BorderWidth,
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HousaveTopAppBarRootPreview() {
    HousaveTheme {
        HousaveTopAppBar(
            title = "Home",
            applyStatusBarPadding = false
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HousaveTopAppBarDetailPreview() {
    HousaveTheme {
        HousaveTopAppBar(
            title = "Bedroom Desk Drawer",
            applyStatusBarPadding = false,
            onBackClick = {},
            actions = {
                IconButton(
                    onClick = {},
                    modifier = Modifier.size(HousaveDimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = "Generate QR label",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )
    }
}
