package neyustira.housave.feature.profile

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import neyustira.housave.BuildConfig
import neyustira.housave.R
import neyustira.housave.core.common.DateFormatter
import neyustira.housave.core.designsystem.component.HousaveOutlinedButton
import neyustira.housave.core.designsystem.component.HousavePrimaryButton
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.BackupActionType
import neyustira.housave.domain.model.BackupLog
import neyustira.housave.domain.model.BackupProvider
import neyustira.housave.domain.model.BackupStatus
import java.util.Locale
import kotlin.system.exitProcess

@Composable
fun ProfileSettingsScreen(
    viewModel: ProfileSettingsViewModel,
    snackbarHostState: SnackbarHostState,
    onManageCategoriesClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingSuggestedName by rememberSaveable { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            val fileName = pendingSuggestedName.ifBlank { viewModel.suggestBackupFileName() }
            viewModel.onAction(
                ProfileSettingsAction.ExportBackupSelected(
                    targetUriString = uri.toString(),
                    suggestedFileName = fileName
                )
            )
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val fileName = resolveSafFileName(context, uri) ?: "housave-backup.zip"
            viewModel.onAction(
                ProfileSettingsAction.RestoreFileSelected(
                    sourceUriString = uri.toString(),
                    fileName = fileName
                )
            )
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is ProfileSettingsUiEvent.BackupExported -> context.getString(
                    R.string.profile_backup_export_success,
                    formatFileSize(event.sizeBytes),
                    event.itemCount
                )
                is ProfileSettingsUiEvent.BackupFailed -> context.getString(
                    when (event.reason) {
                        BackupErrorReason.INVALID_ARCHIVE -> R.string.profile_backup_error_invalid_archive
                        BackupErrorReason.MISSING_DATABASE -> R.string.profile_backup_error_missing_db
                        BackupErrorReason.CORRUPTED_DATABASE -> R.string.profile_backup_error_corrupted_db
                        BackupErrorReason.CHECKSUM_MISMATCH -> R.string.profile_backup_error_checksum
                        BackupErrorReason.PATH_TRAVERSAL -> R.string.profile_backup_error_unsafe_path
                        BackupErrorReason.IO_FAILURE -> R.string.profile_backup_error_io
                        BackupErrorReason.GENERIC -> R.string.profile_backup_error_generic
                    }
                )
                is ProfileSettingsUiEvent.ReminderDaysUpdated -> context.getString(
                    R.string.profile_reminder_updated,
                    event.days
                )
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    ProfileSettingsContent(
        uiState = uiState,
        appVersion = BuildConfig.VERSION_NAME,
        onExportClick = {
            val suggested = viewModel.suggestBackupFileName()
            pendingSuggestedName = suggested
            exportLauncher.launch(suggested)
        },
        onRestoreClick = {
            restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
        },
        onManageCategoriesClick = onManageCategoriesClick,
        onAction = viewModel::onAction,
        onRestartNowClick = { restartAppCleanly(context) },
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSettingsContent(
    uiState: ProfileSettingsUiState,
    appVersion: String,
    onExportClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onManageCategoriesClick: () -> Unit,
    onAction: (ProfileSettingsAction) -> Unit,
    onRestartNowClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = HousaveDimens.ScreenHorizontalPadding,
            vertical = HousaveDimens.Space16
        ),
        verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space16)
    ) {
        item(key = "section_backup") {
            BackupRestoreCard(
                lastBackupAt = uiState.lastBackupAt,
                isExporting = uiState.isExporting,
                isRestoring = uiState.isRestoring,
                onExportClick = onExportClick,
                onRestoreClick = onRestoreClick
            )
        }

        item(key = "section_history_header") {
            Text(
                text = stringResource(R.string.profile_backup_history_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = HousaveDimens.Space4)
            )
        }

        if (uiState.recentLogs.isEmpty()) {
            item(key = "section_history_empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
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
                            .padding(HousaveDimens.CardPadding),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(HousaveDimens.Space20)
                        )
                        Spacer(modifier = Modifier.width(HousaveDimens.Space12))
                        Text(
                            text = stringResource(R.string.profile_backup_history_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = uiState.recentLogs,
                key = { it.id }
            ) { log ->
                BackupLogRow(log = log)
            }
        }

        item(key = "section_org") {
            Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)) {
                Text(
                    text = stringResource(R.string.profile_org_section_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = HousaveDimens.Space4)
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(HousaveRadius.Card),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = HousaveDimens.BorderWidth,
                        color = MaterialTheme.colorScheme.outline
                    )
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onManageCategoriesClick)
                                .padding(HousaveDimens.CardPadding),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(HousaveRadius.Input))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Category,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(HousaveDimens.Space20)
                                )
                            }
                            Spacer(modifier = Modifier.width(HousaveDimens.Space12))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.profile_manage_categories_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(HousaveDimens.Space2))
                                Text(
                                    text = stringResource(R.string.profile_manage_categories_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(
                            thickness = HousaveDimens.BorderWidth,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(HousaveDimens.CardPadding)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(HousaveRadius.Input))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(HousaveDimens.Space20)
                                    )
                                }
                                Spacer(modifier = Modifier.width(HousaveDimens.Space12))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.profile_reminder_default_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(HousaveDimens.Space2))
                                    Text(
                                        text = stringResource(R.string.profile_reminder_default_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(HousaveDimens.Space12))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8),
                                verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space4)
                            ) {
                                ProfileSettingsViewModel.REMINDER_DAY_OPTIONS.forEach { days ->
                                    val selected = uiState.defaultReminderDays == days
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            onAction(
                                                ProfileSettingsAction.UpdateDefaultReminderDays(days)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(
                                                    R.string.profile_reminder_days_option,
                                                    days
                                                ),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = MaterialTheme.colorScheme.outline,
                                            selectedBorderColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.height(HousaveDimens.MinTouchTarget)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "section_about") {
            Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)) {
                Text(
                    text = stringResource(R.string.profile_about_section_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = HousaveDimens.Space4)
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(HousaveRadius.Card),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = HousaveDimens.BorderWidth,
                        color = MaterialTheme.colorScheme.outline
                    )
                ) {
                    Column(modifier = Modifier.padding(HousaveDimens.CardPadding)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(HousaveDimens.Space20)
                            )
                            Spacer(modifier = Modifier.width(HousaveDimens.Space12))
                            Text(
                                text = stringResource(R.string.profile_about_version_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = appVersion,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(HousaveDimens.Space12))
                        HorizontalDivider(
                            thickness = HousaveDimens.BorderWidth,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Spacer(modifier = Modifier.height(HousaveDimens.Space12))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(HousaveDimens.Space20)
                            )
                            Spacer(modifier = Modifier.width(HousaveDimens.Space12))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.profile_about_storage_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(HousaveDimens.Space2))
                                Text(
                                    text = stringResource(R.string.profile_about_storage_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingRestore = uiState.pendingRestoreSelection
    if (pendingRestore != null) {
        AlertDialog(
            onDismissRequest = { onAction(ProfileSettingsAction.DismissRestoreConfirmDialog) },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.profile_restore_confirm_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.profile_restore_confirm_message,
                        pendingRestore.fileName
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { onAction(ProfileSettingsAction.DismissRestoreConfirmDialog) },
                    enabled = !uiState.isRestoring,
                    modifier = Modifier.height(HousaveDimens.MinTouchTarget)
                ) {
                    Text(
                        text = stringResource(R.string.profile_restore_confirm_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onAction(ProfileSettingsAction.ConfirmRestore) },
                    enabled = !uiState.isRestoring,
                    modifier = Modifier.height(HousaveDimens.MinTouchTarget)
                ) {
                    Text(
                        text = stringResource(R.string.profile_restore_confirm_action),
                        color = HousaveTheme.semanticColors.onDangerContainer
                    )
                }
            }
        )
    }

    if (uiState.showRestartRequiredDialog) {
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            ),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.profile_restore_restart_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.profile_restore_restart_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                HousavePrimaryButton(
                    text = stringResource(R.string.profile_restore_restart_action),
                    onClick = onRestartNowClick
                )
            }
        )
    }
}

@Composable
private fun BackupRestoreCard(
    lastBackupAt: Long?,
    isExporting: Boolean,
    isRestoring: Boolean,
    onExportClick: () -> Unit,
    onRestoreClick: () -> Unit
) {
    val lastBackupText = if (lastBackupAt != null) {
        stringResource(
            R.string.profile_backup_last_date,
            DateFormatter.formatDateLocal(lastBackupAt)
        )
    } else {
        stringResource(R.string.profile_backup_never)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = HousaveDimens.BorderWidth,
            color = MaterialTheme.colorScheme.outline
        )
    ) {
        Column(modifier = Modifier.padding(HousaveDimens.Space16)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(HousaveRadius.Input))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Archive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(HousaveDimens.Space24)
                    )
                }
                Spacer(modifier = Modifier.width(HousaveDimens.Space12))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.profile_backup_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(HousaveDimens.Space2))
                    Text(
                        text = lastBackupText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(HousaveDimens.Space10))

            Text(
                text = stringResource(R.string.profile_backup_card_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(HousaveDimens.Space16))

            HousavePrimaryButton(
                text = stringResource(
                    if (isExporting) {
                        R.string.profile_backup_exporting
                    } else {
                        R.string.profile_backup_export
                    }
                ),
                leadingIcon = Icons.Outlined.Archive,
                isLoading = isExporting,
                enabled = !isRestoring,
                onClick = onExportClick
            )

            Spacer(modifier = Modifier.height(HousaveDimens.Space10))

            HousaveOutlinedButton(
                text = stringResource(
                    if (isRestoring) {
                        R.string.profile_backup_restoring
                    } else {
                        R.string.profile_backup_restore
                    }
                ),
                leadingIcon = Icons.Outlined.Restore,
                enabled = !isExporting && !isRestoring,
                onClick = onRestoreClick
            )
        }
    }
}

@Composable
private fun BackupLogRow(log: BackupLog) {
    val semantic = HousaveTheme.semanticColors
    val actionLabel = stringResource(
        when (log.actionType) {
            BackupActionType.BACKUP -> R.string.profile_backup_action_backup
            BackupActionType.RESTORE -> R.string.profile_backup_action_restore
        }
    )
    val statusLabel = stringResource(
        when (log.status) {
            BackupStatus.SUCCESS -> R.string.profile_backup_status_success
            BackupStatus.FAILED -> R.string.profile_backup_status_failed
            BackupStatus.IN_PROGRESS -> R.string.profile_backup_status_in_progress
        }
    )
    val (badgeBg, badgeFg) = when (log.status) {
        BackupStatus.SUCCESS -> semantic.successContainer to semantic.onSuccessContainer
        BackupStatus.FAILED -> semantic.dangerContainer to semantic.onDangerContainer
        BackupStatus.IN_PROGRESS -> semantic.infoContainer to semantic.onInfoContainer
    }
    val itemCountText = pluralStringResource(
        R.plurals.profile_backup_item_count,
        log.itemCount,
        log.itemCount
    )
    val metaText = stringResource(
        R.string.profile_backup_meta_row,
        formatFileSize(log.sizeBytes),
        itemCountText
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HousaveRadius.AccordionCard),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = HousaveDimens.BorderWidth,
            color = MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(HousaveDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(HousaveRadius.SmallControl),
                        color = badgeBg
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            modifier = Modifier.padding(
                                horizontal = HousaveDimens.Space8,
                                vertical = HousaveDimens.Space2
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(HousaveDimens.Space4))
                Text(
                    text = log.fileName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(HousaveDimens.Space2))
                Text(
                    text = if (log.status == BackupStatus.SUCCESS) {
                        "$metaText • ${DateFormatter.formatDateLocal(log.createdAt)}"
                    } else {
                        DateFormatter.formatDateLocal(log.createdAt)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.ENGLISH, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.ENGLISH, "%.1f MB", mb)
}

private fun resolveSafFileName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }
}

private fun restartAppCleanly(context: Context) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
    if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(launchIntent)
    }
    if (context is Activity) {
        context.finishAffinity()
    }
    exitProcess(0)
}

@Preview(showBackground = true)
@Composable
private fun ProfileSettingsContentPreview() {
    HousaveTheme {
        ProfileSettingsContent(
            uiState = ProfileSettingsUiState(
                lastBackupAt = 1_766_900_000_000L,
                defaultReminderDays = 7,
                recentLogs = listOf(
                    BackupLog(
                        id = "log-1",
                        provider = BackupProvider.LOCAL_ZIP,
                        actionType = BackupActionType.BACKUP,
                        status = BackupStatus.SUCCESS,
                        fileName = "housave-backup-20261228-1000.zip",
                        sizeBytes = 2_457_600L,
                        itemCount = 42,
                        createdAt = 1_766_900_000_000L
                    )
                )
            ),
            appVersion = "1.0",
            onExportClick = {},
            onRestoreClick = {},
            onManageCategoriesClick = {},
            onAction = {},
            onRestartNowClick = {}
        )
    }
}
