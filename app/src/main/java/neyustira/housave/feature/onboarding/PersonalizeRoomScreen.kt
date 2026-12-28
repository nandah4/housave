package neyustira.housave.feature.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.Bathtub
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.Desk
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import neyustira.housave.R
import neyustira.housave.core.designsystem.component.HousaveOutlinedButton
import neyustira.housave.core.designsystem.component.HousavePrimaryButton
import neyustira.housave.core.designsystem.component.HousaveTopAppBar
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.RoomPreset

@Composable
fun PersonalizeRoomScreen(
    viewModel: PersonalizeRoomViewModel,
    onNavigateBack: () -> Unit,
    onOnboardingCompleted: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val errorMessage = stringResource(R.string.personalize_error_generic)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                PersonalizeUiEvent.OnboardingCompleted -> onOnboardingCompleted()
                PersonalizeUiEvent.ShowSaveError -> {
                    snackbarHostState.showSnackbar(errorMessage)
                }
            }
        }
    }

    PersonalizeRoomScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizeRoomScreenContent(
    uiState: PersonalizeUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (PersonalizeAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = HousaveTheme.semanticColors

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            HousaveTopAppBar(
                title = "",
                onBackClick = onNavigateBack
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = HousaveDimens.ScreenHorizontalPadding,
                            vertical = HousaveDimens.Space16
                        ),
                    verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
                ) {
                    HousavePrimaryButton(
                        text = stringResource(R.string.personalize_finish),
                        onClick = { onAction(PersonalizeAction.FinishSetup) },
                        enabled = uiState.selectedKeys.isNotEmpty(),
                        isLoading = uiState.isSaving
                    )
                    HousaveOutlinedButton(
                        text = stringResource(R.string.personalize_skip_for_now),
                        onClick = { onAction(PersonalizeAction.SkipForNow) },
                        enabled = !uiState.isSaving
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = HousaveDimens.ScreenHorizontalPadding,
                    vertical = HousaveDimens.Space20
                )
        ) {
            Text(
                text = stringResource(R.string.personalize_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(HousaveDimens.Space8))

            Text(
                text = stringResource(R.string.personalize_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(HousaveDimens.Space16))

            Text(
                text = stringResource(R.string.personalize_selected_count, uiState.selectedKeys.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(HousaveDimens.Space12))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space10),
                verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
            ) {
                uiState.presets.forEach { preset ->
                    val isSelected = preset.key in uiState.selectedKeys
                    RoomPresetChip(
                        label = roomPresetLabel(preset),
                        icon = roomPresetIcon(preset.iconName),
                        selected = isSelected,
                        enabled = !uiState.isSaving,
                        onClick = { onAction(PersonalizeAction.TogglePreset(preset.key)) }
                    )
                }
            }

            if (uiState.hasError) {
                Spacer(modifier = Modifier.height(HousaveDimens.Space16))
                Surface(
                    shape = RoundedCornerShape(HousaveRadius.Input),
                    color = semanticColors.dangerContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.personalize_error_generic),
                        style = MaterialTheme.typography.bodySmall,
                        color = semanticColors.onDangerContainer,
                        modifier = Modifier.padding(HousaveDimens.Space12)
                    )
                }
            }

            Spacer(modifier = Modifier.height(HousaveDimens.Space24))
        }
    }
}

@Composable
private fun RoomPresetChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = HousaveDimens.MinTouchTarget)
            .semantics { this.selected = selected },
        shape = RoundedCornerShape(HousaveRadius.Input),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(HousaveDimens.BorderWidth, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = HousaveDimens.Space14,
                vertical = HousaveDimens.Space12
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (selected) Icons.Rounded.Check else icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(HousaveDimens.Space20)
            )
            Spacer(modifier = Modifier.width(HousaveDimens.Space8))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor
            )
        }
    }
}

@Composable
private fun roomPresetLabel(preset: RoomPreset): String {
    return when (preset.key) {
        "bedroom" -> stringResource(R.string.personalize_preset_bedroom)
        "living_room" -> stringResource(R.string.personalize_preset_living_room)
        "kitchen" -> stringResource(R.string.personalize_preset_kitchen)
        "bathroom" -> stringResource(R.string.personalize_preset_bathroom)
        "daily_bag" -> stringResource(R.string.personalize_preset_daily_bag)
        "home_office" -> stringResource(R.string.personalize_preset_home_office)
        "storage" -> stringResource(R.string.personalize_preset_storage)
        else -> preset.name
    }
}

private fun roomPresetIcon(iconName: String): ImageVector {
    return when (iconName) {
        "bed" -> Icons.Outlined.Bed
        "weekend" -> Icons.Outlined.Weekend
        "kitchen" -> Icons.Outlined.Kitchen
        "bathtub" -> Icons.Outlined.Bathtub
        "backpack" -> Icons.Outlined.Backpack
        "desk" -> Icons.Outlined.Desk
        else -> Icons.Outlined.Inventory2
    }
}

@Preview(showBackground = true)
@Composable
private fun PersonalizeRoomScreenPreview() {
    HousaveTheme {
        PersonalizeRoomScreenContent(
            uiState = PersonalizeUiState(),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {},
            onNavigateBack = {}
        )
    }
}
