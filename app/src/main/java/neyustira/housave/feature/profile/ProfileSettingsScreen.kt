package neyustira.housave.feature.profile

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import neyustira.housave.BuildConfig
import neyustira.housave.R
import neyustira.housave.core.common.DateFormatter
import neyustira.housave.core.designsystem.component.HousaveCompactOutlinedButton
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

private enum class ProfileSheet {
    BACKUP_RESTORE,
    BACKUP_HISTORY,
    EXPIRY_REMINDER,
    ABOUT
}

private val SETTINGS_ICON_BOX_SIZE = 40.dp
private val SETTINGS_ROW_MIN_HEIGHT = 64.dp
private val SETTINGS_DIVIDER_INSET = 66.dp
private val ABOUT_LOGO_SIZE = 88.dp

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
                is ProfileSettingsUiEvent.ReminderDaysUpdated -> if (event.refreshedCount > 0) {
                    context.resources.getQuantityString(
                        R.plurals.profile_reminder_updated_with_count,
                        event.refreshedCount,
                        event.days,
                        event.refreshedCount
                    )
                } else {
                    context.getString(
                        R.string.profile_reminder_updated,
                        event.days
                    )
                }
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

@OptIn(ExperimentalMaterial3Api::class)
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
    var activeSheet by rememberSaveable { mutableStateOf<ProfileSheet?>(null) }
    var wasExporting by remember { mutableStateOf(false) }
    var wasRestoring by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isExporting) {
        if (wasExporting && !uiState.isExporting && activeSheet == ProfileSheet.BACKUP_RESTORE) {
            activeSheet = null
        }
        wasExporting = uiState.isExporting
    }

    LaunchedEffect(uiState.isRestoring, uiState.showRestartRequiredDialog) {
        if (uiState.showRestartRequiredDialog) {
            activeSheet = null
        } else if (wasRestoring && !uiState.isRestoring && activeSheet == ProfileSheet.BACKUP_RESTORE) {
            activeSheet = null
        }
        wasRestoring = uiState.isRestoring
    }

    val backupRowSubtitle = when {
        uiState.isExporting -> stringResource(R.string.profile_backup_exporting)
        uiState.isRestoring -> stringResource(R.string.profile_backup_restoring)
        uiState.lastBackupAt != null -> stringResource(
            R.string.profile_backup_last_date,
            DateFormatter.formatDateLocal(uiState.lastBackupAt)
        )
        else -> stringResource(R.string.profile_backup_never)
    }

    val historyRowSubtitle = if (uiState.recentLogs.isEmpty()) {
        stringResource(R.string.profile_backup_records_empty)
    } else {
        pluralStringResource(
            R.plurals.profile_backup_record_count,
            uiState.recentLogs.size,
            uiState.recentLogs.size
        )
    }

    val reminderRowSubtitle = stringResource(
        R.string.profile_reminder_days_option,
        uiState.defaultReminderDays
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = HousaveDimens.ScreenHorizontalPadding,
            vertical = HousaveDimens.Space16
        ),
        verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space20)
    ) {
        if (uiState.showBackupReminder && !uiState.isExporting && !uiState.isRestoring) {
            item(key = "backup_reminder_banner") {
                BackupReminderBanner(
                    activeItemCount = uiState.activeItemCount,
                    hasPreviousBackup = uiState.lastBackupAt != null,
                    onBackupClick = onExportClick
                )
            }
        }

        item(key = "group_backup_data") {
            SettingsGroupSection(
                title = stringResource(R.string.profile_group_backup_data)
            ) {
                SettingsRow(
                    illustrationRes = R.drawable.ill_profile_backup,
                    title = stringResource(R.string.profile_backup_section_title),
                    subtitle = backupRowSubtitle,
                    onClick = { activeSheet = ProfileSheet.BACKUP_RESTORE }
                )
                InsetHairlineDivider()
                SettingsRow(
                    illustrationRes = R.drawable.ill_profile_history,
                    title = stringResource(R.string.profile_backup_history_title),
                    subtitle = historyRowSubtitle,
                    onClick = { activeSheet = ProfileSheet.BACKUP_HISTORY }
                )
            }
        }

        item(key = "group_org_reminders") {
            SettingsGroupSection(
                title = stringResource(R.string.profile_org_section_title)
            ) {
                SettingsRow(
                    illustrationRes = R.drawable.ill_empty_categories,
                    title = stringResource(R.string.profile_manage_categories_title),
                    subtitle = stringResource(R.string.profile_manage_categories_desc),
                    onClick = onManageCategoriesClick
                )
                InsetHairlineDivider()
                SettingsRow(
                    illustrationRes = R.drawable.ill_profile_reminder,
                    title = stringResource(R.string.profile_reminder_default_title),
                    subtitle = reminderRowSubtitle,
                    onClick = { activeSheet = ProfileSheet.EXPIRY_REMINDER }
                )
            }
        }

        item(key = "group_about") {
            SettingsGroupSection(
                title = stringResource(R.string.profile_group_about)
            ) {
                SettingsRow(
                    illustrationRes = R.drawable.ill_profile_about,
                    title = stringResource(R.string.profile_about_section_title),
                    trailingValue = stringResource(R.string.profile_about_version_short, appVersion),
                    onClick = { activeSheet = ProfileSheet.ABOUT }
                )
            }
        }
    }

    val currentSheet = activeSheet
    if (currentSheet != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                val busy = currentSheet == ProfileSheet.BACKUP_RESTORE &&
                    (uiState.isExporting || uiState.isRestoring)
                if (!busy) {
                    activeSheet = null
                }
            },
            sheetState = sheetState,
            shape = RoundedCornerShape(
                topStart = HousaveRadius.Card,
                topEnd = HousaveRadius.Card
            ),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            when (currentSheet) {
                ProfileSheet.BACKUP_RESTORE -> BackupRestoreSheetContent(
                    lastBackupAt = uiState.lastBackupAt,
                    isExporting = uiState.isExporting,
                    isRestoring = uiState.isRestoring,
                    onExportClick = onExportClick,
                    onRestoreClick = onRestoreClick
                )

                ProfileSheet.BACKUP_HISTORY -> BackupHistorySheetContent(
                    logs = uiState.recentLogs
                )

                ProfileSheet.EXPIRY_REMINDER -> ExpiryReminderSheetContent(
                    selectedDays = uiState.defaultReminderDays,
                    onSelectDays = { days ->
                        onAction(ProfileSettingsAction.UpdateDefaultReminderDays(days))
                        activeSheet = null
                    }
                )

                ProfileSheet.ABOUT -> AboutSheetContent(
                    appVersion = appVersion
                )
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
                    modifier = Modifier.heightIn(min = HousaveDimens.MinTouchTarget)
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
                    modifier = Modifier.heightIn(min = HousaveDimens.MinTouchTarget)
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
private fun BackupReminderBanner(
    activeItemCount: Int,
    hasPreviousBackup: Boolean,
    onBackupClick: () -> Unit
) {
    val semantic = HousaveTheme.semanticColors
    val message = if (hasPreviousBackup) {
        stringResource(R.string.profile_backup_reminder_overdue, activeItemCount)
    } else {
        stringResource(R.string.profile_backup_reminder_never, activeItemCount)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = semantic.warningContainer,
        border = BorderStroke(
            width = HousaveDimens.BorderWidth,
            color = semantic.warning.copy(alpha = 0.28f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(HousaveDimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Archive,
                    contentDescription = null,
                    tint = semantic.onWarningContainer,
                    modifier = Modifier
                        .padding(top = HousaveDimens.Space2)
                        .size(HousaveDimens.Space20)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.profile_backup_reminder_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = semantic.onWarningContainer
                    )
                    Spacer(modifier = Modifier.height(HousaveDimens.Space2))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onWarningContainer
                    )
                }
            }
            HousaveCompactOutlinedButton(
                text = stringResource(R.string.profile_backup_reminder_action),
                leadingIcon = Icons.Outlined.Archive,
                onClick = onBackupClick
            )
        }
    }
}

@Composable
private fun SettingsGroupSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = HousaveDimens.Space4)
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
            Column(content = content)
        }
    }
}

@Composable
private fun SettingsRow(
    @DrawableRes illustrationRes: Int,
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    trailingValue: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SETTINGS_ROW_MIN_HEIGHT)
            .clickable(onClick = onClick)
            .padding(
                horizontal = HousaveDimens.CardPadding,
                vertical = HousaveDimens.Space12
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = illustrationRes),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(SETTINGS_ICON_BOX_SIZE)
        )
        Spacer(modifier = Modifier.width(HousaveDimens.Space12))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(HousaveDimens.Space2))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingValue != null) {
            Spacer(modifier = Modifier.width(HousaveDimens.Space8))
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(HousaveDimens.Space4))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(HousaveDimens.Space20)
        )
    }
}

@Composable
private fun InsetHairlineDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = SETTINGS_DIVIDER_INSET),
        thickness = HousaveDimens.BorderWidth,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun BackupRestoreSheetContent(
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = HousaveDimens.ScreenHorizontalPadding,
                end = HousaveDimens.ScreenHorizontalPadding,
                bottom = HousaveDimens.Space24
            )
    ) {
        Text(
            text = stringResource(R.string.profile_backup_section_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space8))

        Text(
            text = stringResource(R.string.profile_backup_card_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space12))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(HousaveRadius.Input),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(
                width = HousaveDimens.BorderWidth,
                color = MaterialTheme.colorScheme.outline
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(HousaveDimens.Space12),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isExporting || isRestoring) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(HousaveDimens.Space16),
                        strokeWidth = HousaveDimens.Space2,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(HousaveDimens.Space16)
                    )
                }
                Spacer(modifier = Modifier.width(HousaveDimens.Space10))
                Text(
                    text = when {
                        isExporting -> stringResource(R.string.profile_backup_exporting)
                        isRestoring -> stringResource(R.string.profile_backup_restoring)
                        else -> lastBackupText
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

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

@Composable
private fun BackupHistorySheetContent(
    logs: List<BackupLog>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = HousaveDimens.ScreenHorizontalPadding,
                end = HousaveDimens.ScreenHorizontalPadding,
                bottom = HousaveDimens.Space24
            )
    ) {
        Text(
            text = stringResource(R.string.profile_backup_history_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space14))

        if (logs.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(HousaveRadius.Card),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(
                    width = HousaveDimens.BorderWidth,
                    color = MaterialTheme.colorScheme.outline
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = HousaveDimens.Space16,
                            vertical = HousaveDimens.Space24
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(HousaveDimens.StateIconBoxSize)
                            .clip(RoundedCornerShape(HousaveRadius.Card))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(HousaveDimens.Space24)
                        )
                    }
                    Spacer(modifier = Modifier.height(HousaveDimens.Space12))
                    Text(
                        text = stringResource(R.string.profile_backup_history_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
            ) {
                items(
                    items = logs,
                    key = { it.id }
                ) { log ->
                    BackupLogRow(log = log)
                }
            }
        }
    }
}

@Composable
private fun ExpiryReminderSheetContent(
    selectedDays: Int,
    onSelectDays: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = HousaveDimens.ScreenHorizontalPadding,
                end = HousaveDimens.ScreenHorizontalPadding,
                bottom = HousaveDimens.Space24
            )
    ) {
        Text(
            text = stringResource(R.string.profile_reminder_default_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space6))

        Text(
            text = stringResource(R.string.profile_reminder_default_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space14))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(HousaveRadius.Card),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = HousaveDimens.BorderWidth,
                color = MaterialTheme.colorScheme.outline
            )
        ) {
            Column(modifier = Modifier.selectableGroup()) {
                ProfileSettingsViewModel.REMINDER_DAY_OPTIONS.forEachIndexed { index, days ->
                    val selected = selectedDays == days
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .selectable(
                                selected = selected,
                                onClick = { onSelectDays(days) },
                                role = Role.RadioButton
                            )
                            .padding(
                                horizontal = HousaveDimens.CardPadding,
                                vertical = HousaveDimens.Space12
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.profile_reminder_days_option, days),
                            style = if (selected) {
                                MaterialTheme.typography.titleSmall
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(HousaveDimens.Space20)
                            )
                        }
                    }
                    if (index < ProfileSettingsViewModel.REMINDER_DAY_OPTIONS.lastIndex) {
                        HorizontalDivider(
                            thickness = HousaveDimens.BorderWidth,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutSheetContent(
    appVersion: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = HousaveDimens.ScreenHorizontalPadding,
                end = HousaveDimens.ScreenHorizontalPadding,
                bottom = HousaveDimens.Space24
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_brand_logo),
            contentDescription = stringResource(R.string.cd_onboarding_logo),
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(ABOUT_LOGO_SIZE)
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space12))

        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space4))

        Text(
            text = stringResource(R.string.profile_about_version_full, appVersion),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space20))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(HousaveRadius.Card),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(
                width = HousaveDimens.BorderWidth,
                color = MaterialTheme.colorScheme.outline
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(HousaveDimens.CardPadding),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(SETTINGS_ICON_BOX_SIZE)
                        .clip(RoundedCornerShape(HousaveRadius.Input))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(HousaveDimens.Space20)
                    )
                }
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(HousaveDimens.CardPadding)
        ) {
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
            onRestartNowClick = {},
            modifier = Modifier.background(MaterialTheme.colorScheme.background)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BackupReminderBannerPreview() {
    HousaveTheme {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.padding(HousaveDimens.Space16)
        ) {
            BackupReminderBanner(
                activeItemCount = 24,
                hasPreviousBackup = false,
                onBackupClick = {}
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AboutSheetContentPreview() {
    HousaveTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            AboutSheetContent(appVersion = "1.0")
        }
    }
}
