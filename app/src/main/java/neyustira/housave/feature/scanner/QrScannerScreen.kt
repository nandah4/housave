package neyustira.housave.feature.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview as ComposePreview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import neyustira.housave.R
import neyustira.housave.core.designsystem.component.HousaveOutlinedButton
import neyustira.housave.core.designsystem.component.HousavePrimaryButton
import neyustira.housave.core.designsystem.component.HousaveTopAppBar
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.domain.model.ScanContext
import java.util.concurrent.Executors

@Composable
fun QrScannerScreen(
    viewModel: QrScannerViewModel,
    onNavigateBack: () -> Unit,
    onOpenLocation: (String) -> Unit,
    onLocationPicked: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is QrScannerUiEvent.OpenLocation -> onOpenLocation(event.locationId)
                is QrScannerUiEvent.ReturnPickedLocation -> onLocationPicked(event.locationId)
            }
        }
    }

    QrScannerScreenContent(
        uiState = uiState,
        hasCameraPermission = hasCameraPermission,
        permissionRequestedOnce = permissionRequestedOnce,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        onGrantPermissionClick = {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        },
        onOpenSettingsClick = {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            context.startActivity(intent)
        },
        modifier = modifier
    )
}

@Composable
fun QrScannerScreenContent(
    uiState: QrScannerUiState,
    hasCameraPermission: Boolean,
    permissionRequestedOnce: Boolean,
    onAction: (QrScannerAction) -> Unit,
    onNavigateBack: () -> Unit,
    onGrantPermissionClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    cameraContent: @Composable (onAction: (QrScannerAction) -> Unit, isTorchEnabled: Boolean) -> Unit = { action, torch ->
        CameraPreviewAnalyzer(
            isTorchEnabled = torch,
            onCodeDetected = { raw -> action(QrScannerAction.CodeDetected(raw)) },
            onFlashAvailabilityChanged = { hasFlash ->
                action(QrScannerAction.UpdateFlashAvailability(hasFlash))
            },
            onCameraError = { cause ->
                action(QrScannerAction.CameraInitFailed(cause))
            }
        )
    }
) {
    val titleRes = when (uiState.scanContext) {
        ScanContext.OPEN_LOCATION -> R.string.scanner_title_open
        ScanContext.PICK_LOCATION -> R.string.scanner_title_pick
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            HousaveTopAppBar(
                title = stringResource(titleRes),
                onBackClick = onNavigateBack
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!hasCameraPermission) {
                CameraPermissionRationale(
                    showSettingsHint = permissionRequestedOnce,
                    onGrantClick = onGrantPermissionClick,
                    onOpenSettingsClick = onOpenSettingsClick,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                cameraContent(onAction, uiState.isTorchEnabled)

                ViewfinderOverlay(modifier = Modifier.fillMaxSize())

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(HousaveDimens.ScreenHorizontalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
                ) {
                    val errorType = uiState.errorType
                    if (errorType != null) {
                        ScanErrorCard(
                            errorType = errorType,
                            onScanAgain = { onAction(QrScannerAction.ScanAgain) }
                        )
                    } else if (uiState.isResolving) {
                        ResolvingPill()
                    } else {
                        HintPill(scanContext = uiState.scanContext)
                    }

                    // Flash / Torch control bar: entire pill acts as a >=48dp touch target.
                    Surface(
                        onClick = { onAction(QrScannerAction.ToggleTorch) },
                        enabled = uiState.hasFlashUnit,
                        shape = RoundedCornerShape(HousaveRadius.SegmentedTrack),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        border = BorderStroke(
                            width = HousaveDimens.BorderWidth,
                            color = MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = HousaveDimens.MinTouchTarget)
                                .padding(
                                    horizontal = HousaveDimens.Space16,
                                    vertical = HousaveDimens.Space10
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space8)
                        ) {
                            Icon(
                                imageVector = if (uiState.isTorchEnabled) {
                                    Icons.Rounded.FlashOff
                                } else {
                                    Icons.Rounded.FlashOn
                                },
                                contentDescription = null,
                                tint = if (uiState.hasFlashUnit) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                },
                                modifier = Modifier.size(HousaveDimens.Space20)
                            )
                            Text(
                                text = stringResource(
                                    if (uiState.isTorchEnabled) {
                                        R.string.scanner_torch_off
                                    } else {
                                        R.string.scanner_torch_on
                                    }
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (uiState.hasFlashUnit) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraPreviewAnalyzer(
    isTorchEnabled: Boolean,
    onCodeDetected: (String) -> Unit,
    onFlashAvailabilityChanged: (Boolean) -> Unit,
    onCameraError: (Throwable) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnCodeDetected by rememberUpdatedState(onCodeDetected)
    val latestOnFlashChanged by rememberUpdatedState(onFlashAvailabilityChanged)
    val latestOnCameraError by rememberUpdatedState(onCameraError)

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var cameraFailed by remember { mutableStateOf(false) }

    LaunchedEffect(boundCamera, isTorchEnabled) {
        val cam = boundCamera ?: return@LaunchedEffect
        if (cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(isTorchEnabled)
        }
    }

    DisposableEffect(lifecycleOwner, previewView) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val analysisExecutor = Executors.newSingleThreadExecutor()
        val barcodeScanner = BarcodeScanning.getClient()
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var providerRef: ProcessCameraProvider? = null
        var isDisposed = false

        cameraProviderFuture.addListener(
            {
                if (isDisposed) return@addListener
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    providerRef = cameraProvider

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage == null) {
                            imageProxy.close()
                            return@setAnalyzer
                        }
                        val inputImage = InputImage.fromMediaImage(
                            mediaImage,
                            imageProxy.imageInfo.rotationDegrees
                        )
                        barcodeScanner.process(inputImage)
                            .addOnSuccessListener { barcodes ->
                                val raw = barcodes.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf(String::isNotEmpty) }
                                if (raw != null) {
                                    latestOnCodeDetected(raw)
                                }
                            }
                            .addOnCompleteListener {
                                // Always release the frame so CameraX never stalls the analyzer queue.
                                imageProxy.close()
                            }
                    }

                    cameraProvider.unbindAll()
                    val camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageAnalysis
                    )
                    boundCamera = camera
                    latestOnFlashChanged(camera.cameraInfo.hasFlashUnit())
                } catch (throwable: Throwable) {
                    latestOnCameraError(throwable)
                    cameraFailed = true
                }
            },
            mainExecutor
        )

        onDispose {
            isDisposed = true
            providerRef?.unbindAll()
            barcodeScanner.close()
            analysisExecutor.shutdown()
        }
    }

    if (cameraFailed) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.scanner_error_camera),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(HousaveDimens.Space24)
            )
        }
    } else {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun ViewfinderOverlay(modifier: Modifier = Modifier) {
    val frameColor = Color.White
    val scrimColor = Color.Black.copy(alpha = 0.45f)

    Canvas(
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        drawRect(color = scrimColor)

        val frameSize = size.minDimension * 0.64f
        val left = (size.width - frameSize) / 2f
        val top = (size.height - frameSize) / 2.35f
        val radius = 24.dp.toPx()

        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(frameSize, frameSize),
            cornerRadius = CornerRadius(radius, radius),
            blendMode = BlendMode.Clear
        )

        drawRoundRect(
            color = frameColor.copy(alpha = 0.85f),
            topLeft = Offset(left, top),
            size = Size(frameSize, frameSize),
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun HintPill(scanContext: ScanContext) {
    val hintRes = when (scanContext) {
        ScanContext.OPEN_LOCATION -> R.string.scanner_hint_open
        ScanContext.PICK_LOCATION -> R.string.scanner_hint_pick
    }
    Surface(
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline)
    ) {
        Text(
            text = stringResource(hintRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(
                horizontal = HousaveDimens.Space16,
                vertical = HousaveDimens.Space12
            )
        )
    }
}

@Composable
private fun ResolvingPill() {
    Surface(
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = HousaveDimens.Space16,
                vertical = HousaveDimens.Space12
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(HousaveDimens.Space16),
                strokeWidth = HousaveDimens.Space2,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.scanner_resolving),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ScanErrorCard(
    errorType: ScanErrorType,
    onScanAgain: () -> Unit
) {
    val semanticColors = HousaveTheme.semanticColors
    val messageRes = when (errorType) {
        ScanErrorType.ITEM_CODE_UNSUPPORTED -> R.string.scanner_error_item_code
        ScanErrorType.LOCATION_NOT_FOUND -> R.string.scanner_error_not_found
        ScanErrorType.UNRECOGNIZED -> R.string.scanner_error_unrecognized
        ScanErrorType.RESOLVE_FAILED -> R.string.scanner_error_generic
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, semanticColors.danger)
    ) {
        Column(
            modifier = Modifier.padding(HousaveDimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HousaveDimens.Space10)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = stringResource(R.string.cd_error_icon),
                    tint = semanticColors.onDangerContainer,
                    modifier = Modifier.size(HousaveDimens.Space20)
                )
                Text(
                    text = stringResource(messageRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            HousavePrimaryButton(
                text = stringResource(R.string.scanner_scan_again),
                onClick = onScanAgain
            )
        }
    }
}

@Composable
private fun CameraPermissionRationale(
    showSettingsHint: Boolean,
    onGrantClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(HousaveDimens.ScreenHorizontalPadding),
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(HousaveDimens.Space24),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(HousaveDimens.Space12)
        ) {
            Box(
                modifier = Modifier
                    .size(HousaveDimens.StateIconBoxSize)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(HousaveRadius.Card)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(HousaveDimens.Space24)
                )
            }
            Text(
                text = stringResource(R.string.scanner_permission_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.scanner_permission_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (showSettingsHint) {
                Text(
                    text = stringResource(R.string.scanner_permission_settings_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(HousaveDimens.Space4))
            HousavePrimaryButton(
                text = stringResource(R.string.scanner_permission_grant),
                onClick = onGrantClick
            )
            if (showSettingsHint) {
                HousaveOutlinedButton(
                    text = stringResource(R.string.scanner_permission_settings),
                    onClick = onOpenSettingsClick
                )
            }
        }
    }
}

@ComposePreview(showBackground = true)
@Composable
private fun QrScannerPermissionPreview() {
    HousaveTheme {
        QrScannerScreenContent(
            uiState = QrScannerUiState(scanContext = ScanContext.OPEN_LOCATION),
            hasCameraPermission = false,
            permissionRequestedOnce = true,
            onAction = {},
            onNavigateBack = {},
            onGrantPermissionClick = {},
            onOpenSettingsClick = {}
        )
    }
}

@ComposePreview(showBackground = true)
@Composable
private fun QrScannerErrorPreview() {
    HousaveTheme {
        QrScannerScreenContent(
            uiState = QrScannerUiState(
                scanContext = ScanContext.PICK_LOCATION,
                hasFlashUnit = true,
                isPaused = true,
                errorType = ScanErrorType.UNRECOGNIZED
            ),
            hasCameraPermission = true,
            permissionRequestedOnce = false,
            onAction = {},
            onNavigateBack = {},
            onGrantPermissionClick = {},
            onOpenSettingsClick = {},
            cameraContent = { _, _ ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.onSurfaceVariant)
                )
            }
        )
    }
}
