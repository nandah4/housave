package neyustira.housave.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import neyustira.housave.R
import neyustira.housave.core.designsystem.component.HousaveEmptyState
import neyustira.housave.core.designsystem.component.HousaveErrorState
import neyustira.housave.core.designsystem.component.HousaveLoadingState
import neyustira.housave.core.designsystem.component.HousaveOutlinedButton
import neyustira.housave.core.designsystem.component.HousavePrimaryButton
import neyustira.housave.core.designsystem.component.HousaveTextField
import neyustira.housave.core.designsystem.component.HousaveTopAppBar
import neyustira.housave.core.designsystem.component.LocationIconMapper
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.Category

@Composable
fun CategoryManagerScreen(
    viewModel: CategoryManagerViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is CategoryManagerUiEvent.CategoryCreated ->
                    context.getString(R.string.category_manager_saved_created, event.name)
                is CategoryManagerUiEvent.CategoryUpdated ->
                    context.getString(R.string.category_manager_saved_updated, event.name)
                is CategoryManagerUiEvent.CategoryDeleted ->
                    context.getString(R.string.category_manager_deleted, event.name)
                CategoryManagerUiEvent.DefaultCategoryProtected ->
                    context.getString(R.string.category_manager_error_default_protected)
                CategoryManagerUiEvent.GenericError ->
                    context.getString(R.string.category_manager_error_generic)
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    CategoryManagerContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onAction = viewModel::onAction,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManagerContent(
    uiState: CategoryManagerUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onAction: (CategoryManagerAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            HousaveTopAppBar(
                title = stringResource(R.string.category_manager_title),
                onBackClick = onNavigateBack
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = HousaveDimens.BorderWidth,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(
                            horizontal = HousaveDimens.ScreenHorizontalPadding,
                            vertical = HousaveDimens.Space12
                        )
                ) {
                    HousavePrimaryButton(
                        text = stringResource(R.string.category_manager_add),
                        leadingIcon = Icons.Rounded.Add,
                        onClick = { onAction(CategoryManagerAction.OpenAddSheet) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isLoading -> {
                    HousaveLoadingState(
                        message = stringResource(R.string.category_manager_loading),
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                uiState.loadError -> {
                    HousaveErrorState(
                        title = stringResource(R.string.category_manager_error_title),
                        description = stringResource(R.string.category_manager_error_desc),
                        retryLabel = stringResource(R.string.category_manager_retry),
                        onRetry = { onAction(CategoryManagerAction.RetryLoad) },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                uiState.categories.isEmpty() -> {
                    HousaveEmptyState(
                        icon = Icons.Outlined.Category,
                        title = stringResource(R.string.category_manager_empty_title),
                        description = stringResource(R.string.category_manager_empty_desc),
                        actionLabel = stringResource(R.string.category_manager_add),
                        onAction = { onAction(CategoryManagerAction.OpenAddSheet) },
                        illustrationRes = R.drawable.ill_empty_categories,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = HousaveDimens.ScreenHorizontalPadding,
                            vertical = HousaveDimens.Space16
                        ),
                        verticalArrangement = Arrangement.spacedBy(HousaveDimens.CardGapCompact)
                    ) {
                        items(
                            items = uiState.categories,
                            key = { it.category.id }
                        ) { entry ->
                            CategoryRowCard(
                                entry = entry,
                                onEditClick = {
                                    onAction(CategoryManagerAction.OpenEditSheet(entry.category))
                                },
                                onDeleteClick = {
                                    onAction(CategoryManagerAction.RequestDelete(entry.category))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    val editorState = uiState.editorState
    if (editorState != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { onAction(CategoryManagerAction.DismissSheet) },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CategoryEditorSheetContent(
                state = editorState,
                onAction = onAction
            )
        }
    }

    val pendingDelete = uiState.pendingDeleteCategory
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { onAction(CategoryManagerAction.DismissDeleteDialog) },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.category_manager_delete_title, pendingDelete.name),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.category_manager_delete_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { onAction(CategoryManagerAction.DismissDeleteDialog) },
                    enabled = !uiState.isDeleting,
                    modifier = Modifier.height(HousaveDimens.MinTouchTarget)
                ) {
                    Text(
                        text = stringResource(R.string.category_manager_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onAction(CategoryManagerAction.ConfirmDelete) },
                    enabled = !uiState.isDeleting,
                    modifier = Modifier.height(HousaveDimens.MinTouchTarget)
                ) {
                    Text(
                        text = stringResource(R.string.category_manager_delete_confirm),
                        color = HousaveTheme.semanticColors.onDangerContainer
                    )
                }
            }
        )
    }
}

@Composable
private fun CategoryRowCard(
    entry: CategoryListItem,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = entry.category
    val accentColor = remember(category.colorHex) {
        LocationIconMapper.parseColor(category.colorHex)
    }
    val icon = remember(category.iconName) {
        LocationIconMapper.resolveIcon(category.iconName)
    }
    val editCd = stringResource(R.string.cd_edit_category, category.name)
    val deleteCd = stringResource(R.string.cd_delete_category, category.name)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = HousaveDimens.BorderWidth,
            color = MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = HousaveDimens.CardPadding,
                    top = HousaveDimens.Space10,
                    bottom = HousaveDimens.Space10,
                    end = HousaveDimens.Space4
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(HousaveRadius.Input))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(HousaveDimens.Space20)
                )
            }

            Spacer(modifier = Modifier.width(HousaveDimens.Space12))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(HousaveDimens.Space4))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space6),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(HousaveRadius.SmallControl),
                        color = if (category.isDefault) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = stringResource(
                                if (category.isDefault) {
                                    R.string.category_manager_badge_default
                                } else {
                                    R.string.category_manager_badge_custom
                                }
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (category.isDefault) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(
                                horizontal = HousaveDimens.Space8,
                                vertical = HousaveDimens.Space2
                            )
                        )
                    }

                    Text(
                        text = pluralStringResource(
                            R.plurals.category_manager_item_count,
                            entry.itemCount,
                            entry.itemCount
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onEditClick,
                modifier = Modifier.size(HousaveDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = editCd,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!category.isDefault) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(HousaveDimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = deleteCd,
                        tint = HousaveTheme.semanticColors.onDangerContainer
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditorSheetContent(
    state: CategoryEditorState,
    onAction: (CategoryManagerAction) -> Unit
) {
    val errorMessage = when (state.error) {
        CategoryFormError.BLANK_NAME -> stringResource(R.string.category_manager_error_blank)
        CategoryFormError.DUPLICATE_NAME -> stringResource(R.string.category_manager_error_duplicate)
        CategoryFormError.GENERIC -> stringResource(R.string.category_manager_error_generic)
        null -> null
    }
    val selectedColor = remember(state.colorHex) {
        LocationIconMapper.parseColor(state.colorHex)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(
                start = HousaveDimens.ScreenHorizontalPadding,
                end = HousaveDimens.ScreenHorizontalPadding,
                bottom = HousaveDimens.Space24
            )
    ) {
        Text(
            text = stringResource(
                if (state.editingCategoryId != null) {
                    R.string.category_manager_edit_title
                } else {
                    R.string.category_manager_new_title
                }
            ),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space16))

        HousaveTextField(
            value = state.name,
            onValueChange = { onAction(CategoryManagerAction.UpdateName(it)) },
            label = stringResource(R.string.category_manager_name_label),
            placeholder = stringResource(R.string.category_manager_name_placeholder),
            errorText = errorMessage
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space16))

        Text(
            text = stringResource(R.string.category_manager_color_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space8))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
        ) {
            LocationIconMapper.COLOR_SWATCHES.forEach { hex ->
                val swatchColor = LocationIconMapper.parseColor(hex)
                val isSelected = state.colorHex.equals(hex, ignoreCase = true)
                val cd = stringResource(R.string.cd_select_color, hex)
                Box(
                    modifier = Modifier
                        .size(HousaveDimens.MinTouchTarget)
                        .clip(CircleShape)
                        .clickable { onAction(CategoryManagerAction.SelectColor(hex)) }
                        .semantics { contentDescription = cd },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        width = 2.dp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        shape = CircleShape
                                    )
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(HousaveDimens.Space16))

        Text(
            text = stringResource(R.string.category_manager_icon_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space8))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
        ) {
            LocationIconMapper.PICKER_OPTIONS.forEach { option ->
                val isSelected = state.iconName.equals(option.key, ignoreCase = true)
                val cd = stringResource(R.string.cd_select_icon, option.label)
                Surface(
                    modifier = Modifier
                        .size(HousaveDimens.MinTouchTarget)
                        .clip(RoundedCornerShape(HousaveRadius.Input))
                        .clickable { onAction(CategoryManagerAction.SelectIcon(option.key)) }
                        .semantics { contentDescription = cd },
                    shape = RoundedCornerShape(HousaveRadius.Input),
                    color = if (isSelected) {
                        selectedColor.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = if (isSelected) {
                        BorderStroke(width = 1.5.dp, color = selectedColor)
                    } else {
                        null
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = null,
                            tint = if (isSelected) selectedColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(HousaveDimens.Space20)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(HousaveDimens.Space24))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
        ) {
            HousaveOutlinedButton(
                text = stringResource(R.string.category_manager_cancel),
                onClick = { onAction(CategoryManagerAction.DismissSheet) },
                enabled = !state.isSaving,
                modifier = Modifier.weight(1f)
            )
            HousavePrimaryButton(
                text = stringResource(R.string.category_manager_save),
                onClick = { onAction(CategoryManagerAction.SaveCategory) },
                isLoading = state.isSaving,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CategoryManagerContentPreview() {
    HousaveTheme {
        CategoryManagerContent(
            uiState = CategoryManagerUiState(
                isLoading = false,
                categories = listOf(
                    CategoryListItem(
                        category = Category(
                            id = "1",
                            name = "Documents",
                            iconName = "document",
                            colorHex = "#4E342E",
                            isDefault = true,
                            createdAt = 0L,
                            updatedAt = 0L
                        ),
                        itemCount = 6
                    ),
                    CategoryListItem(
                        category = Category(
                            id = "2",
                            name = "Hobby",
                            iconName = "tool",
                            colorHex = "#0F766E",
                            isDefault = false,
                            createdAt = 0L,
                            updatedAt = 0L
                        ),
                        itemCount = 2
                    )
                )
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onNavigateBack = {},
            onAction = {}
        )
    }
}
