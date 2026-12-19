package com.eyeoftheworld.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eyeoftheworld.app.AiInspectionState
import com.eyeoftheworld.app.R
import com.eyeoftheworld.app.VisionHudUiState
import com.eyeoftheworld.app.VisionViewModel
import com.eyeoftheworld.app.ui.components.AiInspectorSheet
import com.eyeoftheworld.app.ui.components.ScanHistorySheet
import com.eyeoftheworld.app.ui.components.VisionHudCanvas
import com.eyeoftheworld.app.ui.components.VisionSettingsSheet
import com.eyeoftheworld.app.ui.theme.CyberEmerald
import com.eyeoftheworld.app.ui.theme.DeepVoid
import com.eyeoftheworld.app.ui.theme.GlassBorder
import com.eyeoftheworld.app.ui.theme.GlassCard
import com.eyeoftheworld.app.ui.theme.GlassPanel
import com.eyeoftheworld.app.ui.theme.LaserCoral
import com.eyeoftheworld.app.ui.theme.MutedSlate
import com.eyeoftheworld.app.ui.theme.NeonCyan
import com.eyeoftheworld.app.ui.theme.SkyIce
import com.eyeoftheworld.app.ui.theme.SolarAmber
import com.eyeoftheworld.app.vision.HudMode
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

private const val TAG = "EyeScreen"

@Composable
fun EyeOfTheWorldScreen(
    viewModel: VisionViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            decodeScaledBitmap(context, uri)?.let { bmp ->
                viewModel.analyzeGalleryBitmap(bmp)
            }
        }
    }

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    if (state.galleryBitmap != null) {
        BackHandler {
            viewModel.clearGalleryMode()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepVoid)
    ) {
        if (!hasCameraPermission && state.galleryBitmap == null) {
            CameraPermissionScreen(
                onRequestCamera = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onPickFromGallery = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            )
        } else {
            if (state.galleryBitmap != null) {
                GalleryVisionViewport(
                    bitmap = state.galleryBitmap!!,
                    state = state,
                    onObjectTapped = { obj -> viewModel.selectObjectAndInspect(obj, state.galleryBitmap) }
                )
            } else {
                LiveCameraViewport(
                    state = state,
                    viewModel = viewModel,
                    onPreviewReady = { previewViewRef = it }
                )

                if (state.isFrozen && state.frozenBitmap != null) {
                    Image(
                        bitmap = state.frozenBitmap!!.asImageBitmap(),
                        contentDescription = "إطار متجمد",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                VisionHudCanvas(
                    hudMode = state.hudMode,
                    trackedObjects = state.trackedObjects,
                    textBlocks = state.textBlocks,
                    edgeField = state.edgeField,
                    sourceWidth = state.overlayWidth,
                    sourceHeight = state.overlayHeight,
                    selectedObjectId = state.selectedObjectId,
                    settings = state.settings,
                    onObjectTapped = { obj ->
                        val bmp = state.frozenBitmap ?: previewViewRef?.bitmap
                        viewModel.selectObjectAndInspect(obj, bmp)
                    }
                )
            }

            // Top HUD Telemetry Bar
            TopTelemetryHud(
                state = state,
                onOpenSettings = { showSettingsSheet = true },
                onOpenHistory = { showHistorySheet = true },
                onPickGallery = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onCloseGallery = { viewModel.clearGalleryMode() },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
            )

            // Bottom HUD Controls
            BottomControlDeck(
                state = state,
                onModeSelected = { viewModel.setHudMode(it) },
                onZoomChanged = { z -> viewModel.updateZoom(z, state.maxZoomRatio) },
                onToggleTorch = { viewModel.toggleTorch() },
                onToggleFreeze = {
                    val bmp = if (state.isFrozen) null else previewViewRef?.bitmap
                    viewModel.toggleFreeze(bmp)
                },
                onDeepAiScan = {
                    val bmp = state.galleryBitmap ?: state.frozenBitmap ?: previewViewRef?.bitmap
                    viewModel.runDeepAiAnalysis(bmp)
                },
                onSwitchCamera = { viewModel.toggleCameraLens() },
                onToggleVoice = {
                    viewModel.updateSettings { it.copy(voiceAnnouncements = !it.voiceAnnouncements) }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )

            if (state.statusMessage != null) {
                LaunchedEffect(state.statusMessage) {
                    delay(2800L)
                    viewModel.clearStatusMessage()
                }
                Surface(
                    color = GlassPanel,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                        .border(1.dp, SolarAmber.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                ) {
                    Text(
                        text = state.statusMessage!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SkyIce,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }

        // Bottom Sheets
        AiInspectorSheet(
            aiState = state.aiState,
            chatMessages = state.chatMessages,
            streamingReply = state.streamingReply,
            isChatBusy = state.isChatBusy,
            chatError = state.chatError,
            onAskFollowUp = { viewModel.askAiFollowUp(it) },
            onRetryAnalysis = {
                val snap = when (val s = state.aiState) {
                    is AiInspectionState.Error -> s.snapshot
                    is AiInspectionState.Success -> s.snapshot
                    else -> previewViewRef?.bitmap
                }
                viewModel.runDeepAiAnalysis(snap)
            },
            onSpeakSummary = { viewModel.speakText(it) },
            onDismiss = { viewModel.dismissAiInspector() }
        )

        if (showSettingsSheet) {
            VisionSettingsSheet(
                settings = state.settings,
                onUpdateSettings = { viewModel.updateSettings(it) },
                onDismiss = { showSettingsSheet = false }
            )
        }

        if (showHistorySheet) {
            ScanHistorySheet(
                history = state.scanHistory,
                fps = state.fps,
                inferenceMs = state.inferenceMs,
                totalDetections = state.totalDetectionsCount,
                onClearHistory = { viewModel.clearScanHistory() },
                onDismiss = { showHistorySheet = false }
            )
        }
    }
}

@Composable
private fun LiveCameraViewport(
    state: VisionHudUiState,
    viewModel: VisionViewModel,
    onPreviewReady: (PreviewView) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraController = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        }
    }

    val objectDetector = remember {
        ObjectDetection.getClient(
            ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
                .enableMultipleObjects()
                .enableClassification()
                .build()
        )
    }

    val imageLabeler = remember {
        ImageLabeling.getClient(
            ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.42f)
                .build()
        )
    }

    val textRecognizer = remember {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    var previewView by remember { mutableStateOf<PreviewView?>(null) }

    LaunchedEffect(state.isFrontCamera) {
        cameraController.cameraSelector = if (state.isFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    LaunchedEffect(state.isTorchOn) {
        runCatching { cameraController.enableTorch(state.isTorchOn) }
    }

    LaunchedEffect(state.zoomRatio) {
        runCatching { cameraController.setZoomRatio(state.zoomRatio) }
    }

    DisposableEffect(lifecycleOwner) {
        val executor = ContextCompat.getMainExecutor(context)
        cameraController.bindToLifecycle(lifecycleOwner)
        cameraController.zoomState.observe(lifecycleOwner) { zoomState ->
            if (zoomState != null) {
                viewModel.updateZoom(zoomState.zoomRatio, zoomState.maxZoomRatio)
            }
        }

        val analyzer = MlKitAnalyzer(
            listOf(objectDetector, imageLabeler, textRecognizer),
            ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED,
            executor
        ) { result ->
            val pv = previewView ?: return@MlKitAnalyzer
            if (pv.width <= 0 || pv.height <= 0) return@MlKitAnalyzer
            val startMs = System.currentTimeMillis()
            val objects = result.getValue(objectDetector).orEmpty()
            val labels = result.getValue(imageLabeler).orEmpty()
            val text = result.getValue(textRecognizer)
            viewModel.onLiveDetections(
                objects = objects,
                labels = labels,
                textResult = text,
                viewWidth = pv.width,
                viewHeight = pv.height,
                processingStartMs = startMs
            )
        }
        cameraController.setImageAnalysisAnalyzer(executor, analyzer)

        onDispose {
            cameraController.clearImageAnalysisAnalyzer()
            cameraController.unbind()
        }
    }

    // Lightweight periodic preview frame sampling for Sobel edge-contour refinement
    LaunchedEffect(previewView, state.isFrozen, state.hudMode, state.settings.edgeRefinementEnabled) {
        while (true) {
            val pv = previewView
            if (pv != null && pv.width > 0 && pv.height > 0 && !state.isFrozen) {
                val bmp = runCatching { pv.bitmap }.getOrNull()
                if (bmp != null) {
                    viewModel.onFrameSampleBitmap(bmp, pv.width, pv.height)
                }
            }
            delay(130L)
        }
    }

    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                controller = cameraController
                previewView = this
                onPreviewReady(this)
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun GalleryVisionViewport(
    bitmap: Bitmap,
    state: VisionHudUiState,
    onObjectTapped: (com.eyeoftheworld.app.vision.TrackedObjectUi) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepVoid),
        contentAlignment = Alignment.Center
    ) {
        val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val scale = min(maxW / bitmap.width.coerceAtLeast(1), maxH / bitmap.height.coerceAtLeast(1))
        val density = LocalDensity.current
        val (dispW, dispH) = with(density) {
            (bitmap.width * scale).toDp() to (bitmap.height * scale).toDp()
        }

        Box(
            modifier = Modifier.size(width = dispW, height = dispH)
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "صورة مختارة للتحليل",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
            VisionHudCanvas(
                hudMode = state.hudMode,
                trackedObjects = state.trackedObjects,
                textBlocks = state.textBlocks,
                edgeField = state.edgeField,
                sourceWidth = state.overlayWidth,
                sourceHeight = state.overlayHeight,
                selectedObjectId = state.selectedObjectId,
                settings = state.settings,
                onObjectTapped = onObjectTapped
            )
        }
    }
}

@Composable
private fun TopTelemetryHud(
    state: VisionHudUiState,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onPickGallery: () -> Unit,
    onCloseGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = GlassPanel,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (state.isFrozen) SolarAmber else CyberEmerald)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = SkyIce
                        )
                        Text(
                            text = if (state.galleryBitmap != null) {
                                "وضع المعرض • ${state.trackedObjects.size} عناصر"
                            } else {
                                "${state.fps} FPS • ${state.inferenceMs}ms • ${state.trackedObjects.size} أهداف"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.galleryBitmap != null) {
                        IconButton(
                            onClick = onCloseGallery,
                            modifier = Modifier.testTag("exit_gallery_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "العودة للكاميرا المباشرة",
                                tint = LaserCoral,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onPickGallery,
                        modifier = Modifier.testTag("pick_gallery_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "تحليل صورة من المعرض",
                            tint = SkyIce,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("open_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "سجل الاكتشافات",
                            tint = SkyIce,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "إعدادات الرؤية",
                            tint = NeonCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Scene Tags Ribbon
        AnimatedVisibility(
            visible = state.sceneTags.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(state.sceneTags) { tag ->
                    Surface(
                        color = GlassPanel,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = "${tag.labelAr} ${(tag.confidence * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkyIce,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomControlDeck(
    state: VisionHudUiState,
    onModeSelected: (HudMode) -> Unit,
    onZoomChanged: (Float) -> Unit,
    onToggleTorch: () -> Unit,
    onToggleFreeze: () -> Unit,
    onDeepAiScan: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Quick tip if objects are visible
        if (state.trackedObjects.isNotEmpty()) {
            Surface(
                color = DeepVoid.copy(alpha = 0.72f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = "انقر على أي إطار حول جسم لتحليله عميقاً بالذكاء الاصطناعي",
                    style = MaterialTheme.typography.bodySmall,
                    color = CyberEmerald,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        // Zoom Slider (Live Camera)
        if (state.galleryBitmap == null && state.maxZoomRatio > 1.05f) {
            Surface(
                color = GlassPanel,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${String.format(Locale.US, "%.1f", state.zoomRatio)}x",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan
                    )
                    Slider(
                        value = state.zoomRatio,
                        onValueChange = onZoomChanged,
                        valueRange = 1f..state.maxZoomRatio.coerceAtLeast(1.1f),
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = NeonCyan
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("camera_zoom_slider")
                    )
                }
            }
        }

        // 4 HUD Modes Switcher
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(HudMode.entries) { mode ->
                val selected = state.hudMode == mode
                Surface(
                    color = if (selected) NeonCyan.copy(alpha = 0.22f) else GlassPanel,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(
                            width = 1.dp,
                            color = if (selected) NeonCyan else GlassBorder,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onModeSelected(mode) }
                        .testTag("hud_mode_${mode.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (mode == HudMode.TACTICAL_RADAR) Icons.Default.Radar else Icons.Default.Visibility,
                            contentDescription = null,
                            tint = if (selected) NeonCyan else MutedSlate,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = mode.titleAr,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (selected) SkyIce else MutedSlate
                        )
                    }
                }
            }
        }

        // Primary Action Dock
        Surface(
            color = GlassPanel,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GlassBorder, RoundedCornerShape(22.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onToggleTorch,
                    enabled = state.galleryBitmap == null && !state.isFrontCamera,
                    modifier = Modifier.testTag("torch_toggle_button")
                ) {
                    Icon(
                        imageVector = if (state.isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = stringResource(R.string.toggle_torch),
                        tint = if (state.isTorchOn) SolarAmber else SkyIce,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = onToggleFreeze,
                    enabled = state.galleryBitmap == null,
                    modifier = Modifier.testTag("freeze_toggle_button")
                ) {
                    Icon(
                        imageVector = if (state.isFrozen) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = stringResource(if (state.isFrozen) R.string.resume_frame else R.string.freeze_frame),
                        tint = if (state.isFrozen) CyberEmerald else SkyIce,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Hero Gemini Deep AI Scan Button
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(listOf(NeonCyan, CyberEmerald))
                        )
                        .clickable { onDeepAiScan() }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("deep_ai_scan_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = DeepVoid,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.ai_deep_scan),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = DeepVoid
                        )
                    }
                }

                IconButton(
                    onClick = onSwitchCamera,
                    enabled = state.galleryBitmap == null,
                    modifier = Modifier.testTag("switch_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Cameraswitch,
                        contentDescription = stringResource(R.string.switch_camera),
                        tint = SkyIce,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = onToggleVoice,
                    modifier = Modifier.testTag("voice_toggle_button")
                ) {
                    Icon(
                        imageVector = if (state.settings.voiceAnnouncements) {
                            Icons.AutoMirrored.Filled.VolumeUp
                        } else {
                            Icons.AutoMirrored.Filled.VolumeOff
                        },
                        contentDescription = "تبديل النطق الصوتي",
                        tint = if (state.settings.voiceAnnouncements) CyberEmerald else MutedSlate,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionScreen(
    onRequestCamera: () -> Unit,
    onPickFromGallery: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(DeepVoid, Color(0xFF0A192F), DeepVoid))
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.eye_world_icon_1797674804264),
                contentDescription = "شعار عين العالم",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(124.dp)
                    .clip(CircleShape)
                    .border(2.dp, NeonCyan.copy(alpha = 0.7f), CircleShape)
            )

            Text(
                text = stringResource(R.string.camera_permission_title),
                style = MaterialTheme.typography.headlineSmall,
                color = SkyIce,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.camera_permission_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate,
                textAlign = TextAlign.Center
            )

            Surface(
                color = GlassCard,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("• تتبع متعدد الأهداف مع تحسين الحدود الهندسية", style = MaterialTheme.typography.bodySmall, color = CyberEmerald)
                    Text("• كشف الحواف الفوري والرادار التكتيكي وقراءة النصوص", style = MaterialTheme.typography.bodySmall, color = NeonCyan)
                    Text("• تحليل ذكي عميق ومحادثة تفاعلية عبر الذكاء الاصطناعي", style = MaterialTheme.typography.bodySmall, color = SolarAmber)
                }
            }

            Button(
                onClick = onRequestCamera,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = DeepVoid
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("grant_camera_permission_button")
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.camera_permission_button),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            OutlinedButton(
                onClick = onPickFromGallery,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("permission_screen_gallery_button")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = CyberEmerald, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.gallery_analyze_cta),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CyberEmerald
                )
            }
        }
    }
}

private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1280): Bitmap? {
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth.coerceAtLeast(1)
        val origH = boundsOpts.outHeight.coerceAtLeast(1)
        var sampleSize = 1
        while (origW / sampleSize > maxDim || origH / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to decode gallery bitmap", e)
        null
    }
}
