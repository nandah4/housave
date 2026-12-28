package neyustira.housave.feature.scanner.component

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import neyustira.housave.R
import neyustira.housave.core.designsystem.component.HousaveOutlinedButton
import neyustira.housave.core.designsystem.component.HousavePrimaryButton
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme

sealed interface QrLabelFeedback {
    data class Saved(val relativePath: String) : QrLabelFeedback
    data object SaveError : QrLabelFeedback
    data object PrintError : QrLabelFeedback
    data object StoragePermissionDenied : QrLabelFeedback
}

data class QrLabelPreviewState(
    val locationId: String,
    val locationName: String,
    val breadcrumb: String,
    val qrCode: String = "",
    val itemCount: Int = 0,
    val labelBitmap: Bitmap? = null,
    val isGenerating: Boolean = true,
    val generateError: Boolean = false,
    val isSavingPng: Boolean = false,
    val feedback: QrLabelFeedback? = null
)

/**
 * Bottom sheet displaying a print-ready location QR label with working
 * Save PNG (Gallery) and Print / PDF (Android PrintManager) actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrLabelPreviewModal(
    state: QrLabelPreviewState,
    onDismissRequest: () -> Unit,
    onSavePngClick: () -> Unit,
    onPrintPdfClick: () -> Unit,
    onStoragePermissionDenied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var awaitingPermissionSave by remember { mutableStateOf(false) }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val shouldSave = awaitingPermissionSave
        awaitingPermissionSave = false
        if (granted && shouldSave) {
            onSavePngClick()
        } else if (!granted) {
            onStoragePermissionDenied()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(
            topStart = HousaveRadius.Card,
            topEnd = HousaveRadius.Card
        ),
        modifier = modifier
    ) {
        QrLabelPreviewSheetContent(
            state = state,
            onSavePngClick = {
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        onSavePngClick()
                    } else {
                        awaitingPermissionSave = true
                        storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    }
                } else {
                    onSavePngClick()
                }
            },
            onPrintPdfClick = onPrintPdfClick
        )
    }
}

@Composable
fun QrLabelPreviewSheetContent(
    state: QrLabelPreviewState,
    onSavePngClick: () -> Unit,
    onPrintPdfClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = HousaveTheme.semanticColors
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .navigationBarsPadding()
            .padding(
                start = HousaveDimens.ScreenHorizontalPadding,
                end = HousaveDimens.ScreenHorizontalPadding,
                bottom = HousaveDimens.Space24
            ),
        verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space14),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space4)
        ) {
            Text(
                text = stringResource(R.string.qr_label_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            val countLabel = if (state.itemCount == 0) {
                stringResource(R.string.qr_label_empty_contents)
            } else {
                pluralStringResource(
                    R.plurals.location_item_count,
                    state.itemCount,
                    state.itemCount
                )
            }
            Text(
                text = "${state.breadcrumb} | $countLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Rendered printable label preview card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(HousaveRadius.Card),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = HousaveDimens.BorderWidth,
                color = MaterialTheme.colorScheme.outline
            )
        ) {
            when {
                state.isGenerating -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = HousaveDimens.Space32),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(HousaveDimens.Space24),
                            strokeWidth = HousaveDimens.Space2,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.qr_label_generating),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                state.generateError || state.labelBitmap == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(HousaveDimens.Space24),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = stringResource(R.string.cd_error_icon),
                            tint = semanticColors.onDangerContainer,
                            modifier = Modifier.size(HousaveDimens.Space24)
                        )
                        Text(
                            text = stringResource(R.string.qr_label_generate_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = semanticColors.onDangerContainer,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> {
                    val imageBitmap = remember(state.labelBitmap) {
                        state.labelBitmap.asImageBitmap()
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(HousaveDimens.Space12),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = stringResource(
                                R.string.cd_qr_label_preview,
                                state.locationName
                            ),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        val feedback = state.feedback
        if (feedback != null) {
            val isSuccess = feedback is QrLabelFeedback.Saved
            val containerColor = if (isSuccess) {
                semanticColors.successContainer
            } else {
                semanticColors.dangerContainer
            }
            val contentColor = if (isSuccess) {
                semanticColors.onSuccessContainer
            } else {
                semanticColors.onDangerContainer
            }
            val message = when (feedback) {
                is QrLabelFeedback.Saved -> stringResource(
                    R.string.qr_label_saved_success,
                    feedback.relativePath
                )
                QrLabelFeedback.SaveError -> stringResource(R.string.qr_label_save_error)
                QrLabelFeedback.PrintError -> stringResource(R.string.qr_label_print_error)
                QrLabelFeedback.StoragePermissionDenied -> stringResource(
                    R.string.qr_label_storage_permission_denied
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(HousaveRadius.Input),
                color = containerColor
            ) {
                Row(
                    modifier = Modifier.padding(HousaveDimens.Space12),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isSuccess) {
                            Icons.Outlined.CheckCircle
                        } else {
                            Icons.Outlined.ErrorOutline
                        },
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(HousaveDimens.Space20)
                    )
                    Spacer(modifier = Modifier.width(HousaveDimens.Space8))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor
                    )
                }
            }
        }

        val readyToExport = !state.isGenerating && !state.generateError && state.labelBitmap != null
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
        ) {
            HousavePrimaryButton(
                text = stringResource(
                    if (state.isSavingPng) R.string.qr_label_saving_png else R.string.qr_label_save_png
                ),
                onClick = onSavePngClick,
                enabled = readyToExport,
                isLoading = state.isSavingPng,
                leadingIcon = Icons.Outlined.Download,
                modifier = Modifier.weight(1f)
            )
            HousaveOutlinedButton(
                text = stringResource(R.string.qr_label_print_pdf),
                onClick = onPrintPdfClick,
                enabled = readyToExport && !state.isSavingPng,
                leadingIcon = Icons.Outlined.Print,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun QrLabelPreviewSheetContentPreview() {
    val previewBitmap = remember {
        Bitmap.createBitmap(420, 420, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.WHITE)
        }
    }
    HousaveTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                QrLabelPreviewSheetContent(
                    state = QrLabelPreviewState(
                        locationId = "loc-1",
                        locationName = "Medicine Box",
                        breadcrumb = "Bathroom > Cabinet > Medicine Box",
                        qrCode = "HS-LOC-A1B2C3D4",
                        itemCount = 4,
                        labelBitmap = previewBitmap,
                        isGenerating = false,
                        feedback = QrLabelFeedback.Saved("Pictures/Housave/housave_medicine_box.png")
                    ),
                    onSavePngClick = {},
                    onPrintPdfClick = {}
                )
            }
        }
    }
}
