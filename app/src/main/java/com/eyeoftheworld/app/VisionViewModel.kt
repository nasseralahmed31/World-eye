package com.eyeoftheworld.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eyeoftheworld.app.ai.DeepAnalysisResult
import com.eyeoftheworld.app.ai.GeminiVisionRepository
import com.eyeoftheworld.app.ai.VisionChatMessage
import com.eyeoftheworld.app.data.SettingsRepository
import com.eyeoftheworld.app.vision.BoundaryContourAnalyzer
import com.eyeoftheworld.app.vision.DetectedTextBlock
import com.eyeoftheworld.app.vision.EdgeField
import com.eyeoftheworld.app.vision.HudMode
import com.eyeoftheworld.app.vision.LabelUtils
import com.eyeoftheworld.app.vision.ScanLogEntry
import com.eyeoftheworld.app.vision.SceneTag
import com.eyeoftheworld.app.vision.TrackedObjectUi
import com.eyeoftheworld.app.vision.VisionSettings
import com.eyeoftheworld.app.voice.SmartVoiceAnnouncer
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabel
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.roundToInt

private const val TAG = "VisionViewModel"

sealed interface AiInspectionState {
    data object Idle : AiInspectionState
    data class Loading(val focusLabel: String?, val snapshot: Bitmap) : AiInspectionState
    data class Success(
        val result: DeepAnalysisResult,
        val snapshot: Bitmap,
        val focusLabel: String?
    ) : AiInspectionState
    data class Error(val message: String, val snapshot: Bitmap) : AiInspectionState
}

data class VisionHudUiState(
    val hudMode: HudMode = HudMode.NEON_HUD,
    val trackedObjects: List<TrackedObjectUi> = emptyList(),
    val sceneTags: List<SceneTag> = emptyList(),
    val textBlocks: List<DetectedTextBlock> = emptyList(),
    val edgeField: EdgeField? = null,
    val overlayWidth: Int = 1,
    val overlayHeight: Int = 1,
    val fps: Int = 0,
    val inferenceMs: Long = 0L,
    val totalDetectionsCount: Int = 0,
    val isFrozen: Boolean = false,
    val frozenBitmap: Bitmap? = null,
    val galleryBitmap: Bitmap? = null,
    val isFrontCamera: Boolean = false,
    val isTorchOn: Boolean = false,
    val zoomRatio: Float = 1f,
    val maxZoomRatio: Float = 4f,
    val selectedObjectId: Int? = null,
    val aiState: AiInspectionState = AiInspectionState.Idle,
    val chatMessages: List<VisionChatMessage> = emptyList(),
    val streamingReply: String? = null,
    val isChatBusy: Boolean = false,
    val chatError: String? = null,
    val settings: VisionSettings = VisionSettings(),
    val scanHistory: List<ScanLogEntry> = emptyList(),
    val statusMessage: String? = null
)

class VisionViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val geminiRepo = GeminiVisionRepository()
    private val voiceAnnouncer = SmartVoiceAnnouncer(application)
    private val tracker = ObjectTracker(maxMissedFrames = 6, minimumIou = 0.22f, smoothingAlpha = 0.48f)

    private val _uiState = MutableStateFlow(VisionHudUiState())
    val uiState: StateFlow<VisionHudUiState> = _uiState.asStateFlow()

    private val isProcessingEdges = AtomicBoolean(false)
    @Volatile
    private var latestEdgeMap: BoundaryContourAnalyzer.EdgeMap? = null
    @Volatile
    private var lastEdgeComputeAt = 0L
    private var lastFrameTimestamp = 0L
    private var aiJob: Job? = null
    private var chatJob: Job? = null
    private var lastAutoLogAt = 0L

    private val galleryObjectDetector by lazy {
        ObjectDetection.getClient(
            ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
                .enableMultipleObjects()
                .enableClassification()
                .build()
        )
    }

    private val galleryImageLabeler by lazy {
        ImageLabeling.getClient(
            ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.45f)
                .build()
        )
    }

    private val galleryTextRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { loaded ->
                _uiState.update { it.copy(settings = loaded) }
            }
        }
    }

    fun setHudMode(mode: HudMode) {
        _uiState.update { it.copy(hudMode = mode) }
    }

    fun toggleCameraLens() {
        tracker.reset()
        _uiState.update {
            it.copy(
                isFrontCamera = !it.isFrontCamera,
                isTorchOn = false,
                trackedObjects = emptyList(),
                selectedObjectId = null
            )
        }
    }

    fun toggleTorch() {
        _uiState.update { state ->
            if (state.isFrontCamera) state else state.copy(isTorchOn = !state.isTorchOn)
        }
    }

    fun updateZoom(ratio: Float, maxZoom: Float) {
        _uiState.update {
            it.copy(
                zoomRatio = ratio.coerceIn(1f, maxZoom.coerceAtLeast(1f)),
                maxZoomRatio = maxZoom.coerceAtLeast(1f)
            )
        }
    }

    fun toggleFreeze(currentPreviewBitmap: Bitmap?) {
        _uiState.update { state ->
            if (state.isFrozen) {
                state.copy(isFrozen = false, frozenBitmap = null, selectedObjectId = null)
            } else {
                state.copy(isFrozen = true, frozenBitmap = currentPreviewBitmap)
            }
        }
    }

    fun clearGalleryMode() {
        tracker.reset()
        _uiState.update {
            it.copy(
                galleryBitmap = null,
                trackedObjects = emptyList(),
                sceneTags = emptyList(),
                textBlocks = emptyList(),
                edgeField = null,
                selectedObjectId = null
            )
        }
    }

    fun updateSettings(transform: (VisionSettings) -> VisionSettings) {
        viewModelScope.launch {
            settingsRepository.updateSettings(transform)
        }
    }

    fun onFrameSampleBitmap(previewBitmap: Bitmap, viewWidth: Int, viewHeight: Int) {
        val state = _uiState.value
        if (state.isFrozen || state.galleryBitmap != null) return

        val now = System.currentTimeMillis()
        val needsEdge = state.hudMode == HudMode.CONTOUR_SCAN || state.settings.edgeRefinementEnabled
        if (!needsEdge || now - lastEdgeComputeAt < 110L) {
            previewBitmap.recycle()
            return
        }
        if (!isProcessingEdges.compareAndSet(false, true)) {
            previewBitmap.recycle()
            return
        }
        lastEdgeComputeAt = now

        viewModelScope.launch(Dispatchers.Default) {
            try {
                val edgeMap = BoundaryContourAnalyzer.computeEdgeMap(
                    bitmap = previewBitmap,
                    targetMaxDim = if (_uiState.value.hudMode == HudMode.CONTOUR_SCAN) 156 else 120
                )
                latestEdgeMap = edgeMap
                if (_uiState.value.hudMode == HudMode.CONTOUR_SCAN) {
                    val field = BoundaryContourAnalyzer.extractEdgeField(edgeMap, maxPoints = 1700)
                    _uiState.update {
                        it.copy(
                            edgeField = field,
                            overlayWidth = viewWidth.coerceAtLeast(1),
                            overlayHeight = viewHeight.coerceAtLeast(1)
                        )
                    }
                } else if (_uiState.value.edgeField != null) {
                    _uiState.update { it.copy(edgeField = null) }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Edge map computation skipped", e)
            } finally {
                previewBitmap.recycle()
                isProcessingEdges.set(false)
            }
        }
    }

    fun onLiveDetections(
        objects: List<DetectedObject>,
        labels: List<ImageLabel>,
        textResult: Text?,
        viewWidth: Int,
        viewHeight: Int,
        processingStartMs: Long
    ) {
        val state = _uiState.value
        if (state.isFrozen || state.galleryBitmap != null) return

        val now = System.currentTimeMillis()
        val delta = (now - lastFrameTimestamp).coerceAtLeast(1L)
        val instantaneousFps = if (lastFrameTimestamp == 0L) 30 else (1000L / delta).toInt().coerceIn(1, 60)
        lastFrameTimestamp = now

        val edgeMap = latestEdgeMap
        val settings = state.settings
        val threshold = settings.confidenceThreshold

        val mappedDetections = objects.mapIndexedNotNull { idx, obj ->
            val topLabel = obj.labels.maxByOrNull { it.confidence }
            val conf = topLabel?.confidence ?: 0.65f
            if (conf < threshold) return@mapIndexedNotNull null

            val rawName = topLabel?.text?.takeIf { it.isNotBlank() } ?: "Object"
            val rect = RectF(obj.boundingBox)
            val boundary = if (edgeMap != null && settings.showContours) {
                BoundaryContourAnalyzer.refineAndExtractContour(
                    edgeMap = edgeMap,
                    boundsInView = rect,
                    viewWidth = viewWidth.toFloat(),
                    viewHeight = viewHeight.toFloat(),
                    enableRefinement = settings.edgeRefinementEnabled
                )
            } else {
                null
            }

            Detection(
                labelIndex = topLabel?.index ?: idx,
                confidence = conf,
                bounds = rect,
                labelName = rawName,
                externalId = obj.trackingId,
                refinedBounds = boundary?.refinedBounds ?: rect,
                contour = boundary?.contourPoints ?: emptyList(),
                edgeClarity = boundary?.edgeClarityPercent ?: 62
            )
        }

        val tracked = tracker.update(mappedDetections).map { t ->
            val raw = t.labelName.ifBlank { LabelUtils.getLabelAr(t.labelIndex) }
            TrackedObjectUi(
                id = t.id,
                labelAr = LabelUtils.translateLabel(raw),
                labelEn = raw,
                categoryKey = LabelUtils.categoryKey(raw),
                confidence = t.confidence,
                smoothedBounds = t.bounds,
                refinedBounds = t.refinedBounds,
                contourPoints = t.contour,
                velocityX = t.velocityX,
                velocityY = t.velocityY,
                dwellFrames = t.dwellFrames,
                edgeClarityPercent = t.edgeClarity
            )
        }

        val tags = labels
            .filter { it.confidence >= threshold }
            .sortedByDescending { it.confidence }
            .take(6)
            .map {
                SceneTag(
                    labelAr = LabelUtils.translateLabel(it.text),
                    labelEn = it.text,
                    confidence = it.confidence
                )
            }

        val blocks = textResult?.textBlocks?.mapNotNull { block ->
            val box = block.boundingBox ?: return@mapNotNull null
            if (block.text.isBlank()) null else DetectedTextBlock(block.text.trim(), RectF(box))
        }.orEmpty()

        if (settings.voiceAnnouncements && tracked.isNotEmpty()) {
            val lead = tracked.maxByOrNull { it.confidence }
            if (lead != null && lead.confidence >= 0.6f) {
                voiceAnnouncer.announceIfNew("تم رصد ${lead.labelAr}")
            }
        }

        val inferenceMs = (now - processingStartMs).coerceIn(4L, 450L)

        _uiState.update { current ->
            val shouldLog = tracked.isNotEmpty() && now - lastAutoLogAt > 9000L
            val updatedHistory = if (shouldLog) {
                lastAutoLogAt = now
                val entry = ScanLogEntry(
                    id = now,
                    timestampMs = now,
                    objectCount = tracked.size,
                    topLabels = tracked.take(3).map { it.labelAr }.distinct(),
                    summaryText = tags.take(3).joinToString(" • ") { it.labelAr }
                        .ifBlank { tracked.joinToString(" • ") { it.labelAr } },
                    isAiAnalyzed = false
                )
                (listOf(entry) + current.scanHistory).take(25)
            } else {
                current.scanHistory
            }

            current.copy(
                trackedObjects = tracked,
                sceneTags = tags,
                textBlocks = blocks,
                overlayWidth = viewWidth.coerceAtLeast(1),
                overlayHeight = viewHeight.coerceAtLeast(1),
                fps = instantaneousFps,
                inferenceMs = inferenceMs,
                totalDetectionsCount = current.totalDetectionsCount + tracked.size,
                scanHistory = updatedHistory
            )
        }
    }

    fun analyzeGalleryBitmap(bitmap: Bitmap) {
        tracker.reset()
        _uiState.update {
            it.copy(
                galleryBitmap = bitmap,
                isFrozen = false,
                frozenBitmap = null,
                selectedObjectId = null,
                trackedObjects = emptyList(),
                sceneTags = emptyList(),
                textBlocks = emptyList()
            )
        }

        viewModelScope.launch {
            val start = System.currentTimeMillis()
            val input = InputImage.fromBitmap(bitmap, 0)
            val edgeMap = withContext(Dispatchers.Default) {
                BoundaryContourAnalyzer.computeEdgeMap(bitmap, targetMaxDim = 180)
            }
            val edgeField = withContext(Dispatchers.Default) {
                BoundaryContourAnalyzer.extractEdgeField(edgeMap, maxPoints = 2000)
            }

            val objects = runCatching { awaitTask(galleryObjectDetector.process(input)) }.getOrDefault(emptyList())
            val labels = runCatching { awaitTask(galleryImageLabeler.process(input)) }.getOrDefault(emptyList())
            val text = runCatching { awaitTask(galleryTextRecognizer.process(input)) }.getOrNull()

            val w = bitmap.width.toFloat()
            val h = bitmap.height.toFloat()
            val settings = _uiState.value.settings

            val tracked = objects.mapIndexed { idx, obj ->
                val topLabel = obj.labels.maxByOrNull { it.confidence }
                val rawName = topLabel?.text?.takeIf { it.isNotBlank() } ?: "Object"
                val rect = RectF(obj.boundingBox)
                val boundary = BoundaryContourAnalyzer.refineAndExtractContour(
                    edgeMap = edgeMap,
                    boundsInView = rect,
                    viewWidth = w,
                    viewHeight = h,
                    enableRefinement = settings.edgeRefinementEnabled
                )
                TrackedObjectUi(
                    id = idx + 1,
                    labelAr = LabelUtils.translateLabel(rawName),
                    labelEn = rawName,
                    categoryKey = LabelUtils.categoryKey(rawName),
                    confidence = topLabel?.confidence ?: 0.72f,
                    smoothedBounds = rect,
                    refinedBounds = boundary.refinedBounds,
                    contourPoints = boundary.contourPoints,
                    velocityX = 0f,
                    velocityY = 0f,
                    dwellFrames = 1,
                    edgeClarityPercent = boundary.edgeClarityPercent
                )
            }

            val tags = labels.sortedByDescending { it.confidence }.take(6).map {
                SceneTag(LabelUtils.translateLabel(it.text), it.text, it.confidence)
            }
            val blocks = text?.textBlocks?.mapNotNull { b ->
                val box = b.boundingBox ?: return@mapNotNull null
                if (b.text.isBlank()) null else DetectedTextBlock(b.text.trim(), RectF(box))
            }.orEmpty()

            val now = System.currentTimeMillis()
            val log = ScanLogEntry(
                id = now,
                timestampMs = now,
                objectCount = tracked.size,
                topLabels = (tracked.map { it.labelAr } + tags.map { it.labelAr }).distinct().take(3),
                summaryText = "تحليل صورة من المعرض (${tracked.size} عناصر)",
                isAiAnalyzed = false,
                thumbnail = scaleThumbnail(bitmap)
            )

            _uiState.update {
                it.copy(
                    trackedObjects = tracked,
                    sceneTags = tags,
                    textBlocks = blocks,
                    edgeField = edgeField,
                    overlayWidth = bitmap.width.coerceAtLeast(1),
                    overlayHeight = bitmap.height.coerceAtLeast(1),
                    inferenceMs = (now - start).coerceAtLeast(12L),
                    scanHistory = (listOf(log) + it.scanHistory).take(25)
                )
            }
        }
    }

    fun selectObjectAndInspect(obj: TrackedObjectUi, frameBitmap: Bitmap?) {
        val source = _uiState.value.galleryBitmap ?: _uiState.value.frozenBitmap ?: frameBitmap ?: return
        _uiState.update { it.copy(selectedObjectId = obj.id) }
        val cropped = cropObjectWithPadding(
            source = source,
            bounds = obj.refinedBounds,
            viewWidth = _uiState.value.overlayWidth,
            viewHeight = _uiState.value.overlayHeight
        )
        runDeepAiAnalysis(snapshot = cropped, focusLabel = "${obj.labelAr} (${obj.labelEn})")
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun runDeepAiAnalysis(snapshot: Bitmap?, focusLabel: String? = null) {
        val targetBitmap = snapshot ?: _uiState.value.galleryBitmap ?: _uiState.value.frozenBitmap
        if (targetBitmap == null) {
            _uiState.update {
                it.copy(statusMessage = "بانتظار جاهزية إطار الكاميرا، أو اختر صورة من المعرض للتحليل.")
            }
            return
        }
        aiJob?.cancel()
        chatJob?.cancel()

        val sceneHints = _uiState.value.sceneTags.map { it.labelAr } +
            _uiState.value.trackedObjects.map { it.labelAr }

        aiJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    aiState = AiInspectionState.Loading(focusLabel, targetBitmap),
                    chatMessages = emptyList(),
                    streamingReply = null,
                    chatError = null
                )
            }
            try {
                val result = geminiRepo.analyzeVisualScene(
                    bitmap = targetBitmap,
                    focusLabel = focusLabel,
                    detectedLabels = sceneHints.distinct().take(6)
                )
                val now = System.currentTimeMillis()
                val logEntry = ScanLogEntry(
                    id = now,
                    timestampMs = now,
                    objectCount = _uiState.value.trackedObjects.size.coerceAtLeast(1),
                    topLabels = listOf(result.titleAr, result.category),
                    summaryText = result.detailedSummary.take(90),
                    isAiAnalyzed = true,
                    thumbnail = scaleThumbnail(targetBitmap)
                )
                _uiState.update {
                    it.copy(
                        aiState = AiInspectionState.Success(result, targetBitmap, focusLabel),
                        scanHistory = (listOf(logEntry) + it.scanHistory).take(25)
                    )
                }
                if (_uiState.value.settings.voiceAnnouncements) {
                    voiceAnnouncer.speakImmediate("${result.titleAr}. ${result.detailedSummary}")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Deep AI analysis timed out", e)
                _uiState.update {
                    it.copy(
                        aiState = AiInspectionState.Error(
                            "انتهت مهلة الاتصال بخدمة الذكاء الاصطناعي. حاول مرة أخرى.",
                            targetBitmap
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Deep AI analysis failed", e)
                _uiState.update {
                    it.copy(
                        aiState = AiInspectionState.Error(
                            e.localizedMessage ?: "تعذر إتمام التحليل الذكي. تأكد من الاتصال بالإنترنت.",
                            targetBitmap
                        )
                    )
                }
            }
        }
    }

    fun askAiFollowUp(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return

        val successState = _uiState.value.aiState as? AiInspectionState.Success ?: return
        chatJob?.cancel()

        val priorHistory = _uiState.value.chatMessages
        val updatedWithUser = priorHistory + VisionChatMessage(isUser = true, text = trimmed)

        chatJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    chatMessages = updatedWithUser,
                    streamingReply = "",
                    isChatBusy = true,
                    chatError = null
                )
            }
            try {
                val answer = geminiRepo.askFollowUp(
                    bitmap = successState.snapshot,
                    analysisContext = successState.result,
                    history = priorHistory,
                    question = trimmed
                ) { partial ->
                    _uiState.update { it.copy(streamingReply = partial) }
                }
                _uiState.update {
                    it.copy(
                        chatMessages = updatedWithUser + VisionChatMessage(isUser = false, text = answer),
                        streamingReply = null,
                        isChatBusy = false
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI follow-up timed out", e)
                _uiState.update {
                    it.copy(
                        streamingReply = null,
                        isChatBusy = false,
                        chatError = "انتهت مهلة الرد. يرجى المحاولة مجدداً."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI follow-up failed", e)
                _uiState.update {
                    it.copy(
                        streamingReply = null,
                        isChatBusy = false,
                        chatError = e.localizedMessage ?: "حدث خطأ أثناء المحادثة."
                    )
                }
            }
        }
    }

    fun speakText(text: String) {
        voiceAnnouncer.speakImmediate(text)
    }

    fun dismissAiInspector() {
        aiJob?.cancel()
        chatJob?.cancel()
        voiceAnnouncer.stop()
        _uiState.update {
            it.copy(
                aiState = AiInspectionState.Idle,
                selectedObjectId = null,
                chatMessages = emptyList(),
                streamingReply = null,
                isChatBusy = false,
                chatError = null
            )
        }
    }

    fun clearScanHistory() {
        _uiState.update { it.copy(scanHistory = emptyList()) }
    }

    private fun cropObjectWithPadding(
        source: Bitmap,
        bounds: RectF,
        viewWidth: Int,
        viewHeight: Int
    ): Bitmap {
        if (viewWidth <= 1 || viewHeight <= 1) return source
        val sx = source.width.toFloat() / viewWidth
        val sy = source.height.toFloat() / viewHeight

        val rawLeft = bounds.left * sx
        val rawTop = bounds.top * sy
        val rawRight = bounds.right * sx
        val rawBottom = bounds.bottom * sy
        val padX = (rawRight - rawLeft) * 0.14f
        val padY = (rawBottom - rawTop) * 0.14f

        val left = (rawLeft - padX).roundToInt().coerceIn(0, source.width - 2)
        val top = (rawTop - padY).roundToInt().coerceIn(0, source.height - 2)
        val right = (rawRight + padX).roundToInt().coerceIn(left + 2, source.width)
        val bottom = (rawBottom + padY).roundToInt().coerceIn(top + 2, source.height)

        return runCatching {
            Bitmap.createBitmap(source, left, top, right - left, bottom - top)
        }.getOrDefault(source)
    }

    private fun scaleThumbnail(source: Bitmap): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val target = 96
        val scale = target.toFloat() / maxOf(w, h)
        return Bitmap.createScaledBitmap(
            source,
            (w * scale).roundToInt().coerceAtLeast(1),
            (h * scale).roundToInt().coerceAtLeast(1),
            true
        )
    }

    private suspend fun <T> awaitTask(task: com.google.android.gms.tasks.Task<T>): T =
        suspendCancellableCoroutine { cont ->
            task.addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }.addOnFailureListener { e ->
                if (cont.isActive) cont.resumeWith(Result.failure(e))
            }
        }

    override fun onCleared() {
        voiceAnnouncer.shutdown()
        super.onCleared()
    }
}
