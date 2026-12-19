package com.eyeoftheworld.app.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "GeminiVisionRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class DeepAnalysisResult(
    val titleAr: String,
    val titleEn: String,
    val category: String,
    val materialAndColors: String,
    val boundaryAndGeometry: String,
    val detailedSummary: String,
    val practicalInsights: List<String>,
    val suggestedQuestions: List<String>
)

data class VisionChatMessage(
    val isUser: Boolean,
    val text: String
)

class GeminiVisionRepository {

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "titleAr" to Schema.string(description = "Precise Arabic name of the main object or scene"),
            "titleEn" to Schema.string(description = "Precise English name of the main object or scene"),
            "category" to Schema.string(description = "Short Arabic category label"),
            "materialAndColors" to Schema.string(description = "Visible materials, textures, colors, and physical state in Arabic"),
            "boundaryAndGeometry" to Schema.string(description = "Shape, edges, silhouette boundaries, and spatial orientation in Arabic"),
            "detailedSummary" to Schema.string(description = "Rich Arabic visual analysis of the subject and surrounding context"),
            "practicalInsights" to Schema.array(
                items = Schema.string(),
                description = "3 concise Arabic practical observations, safety tips, or smart insights"
            ),
            "suggestedQuestions" to Schema.array(
                items = Schema.string(),
                description = "3 short Arabic follow-up questions the user might ask about this object"
            )
        )
    )

    private val systemPrompt = content {
        text(
            "أنت محرك الرؤية البصرية الذكي لتطبيق (عين العالم). " +
                "حلل الصور بدقة علمية وبصرية فائقة مع التركيز على تحديد هوية الأشياء، " +
                "وصف حدودها وحوافها الهندسية، خاماتها، ووضعها في المشهد باللغة العربية الواضحة."
        )
    }

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = analysisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStructuredModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackStructuredModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primaryChatModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = chatConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun ensureFirebaseReady() {
        val app = runCatching { FirebaseApp.getInstance() }.getOrNull()
        if (app == null) {
            throw IllegalStateException(
                "خدمة الذكاء الاصطناعي السحابي غير مفعلة في هذه النسخة لعدم توفر ملف google-services.json."
            )
        }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        ensureFirebaseReady()
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeVisualScene(
        bitmap: Bitmap,
        focusLabel: String?,
        detectedLabels: List<String>
    ): DeepAnalysisResult {
        val prepared = prepareBitmap(bitmap, maxDim = 960)
        val contextHint = buildString {
            append("حلل هذه الصورة بدقة متقدمة. ")
            if (!focusLabel.isNullOrBlank()) {
                append("التركيز الرئيسي على العنصر المحدد: ($focusLabel). ")
            }
            if (detectedLabels.isNotEmpty()) {
                append("العناصر المكتشفة مبدئياً في المشهد: ${detectedLabels.joinToString("، ")}. ")
            }
            append("قدم تحليلاً شاملاً لهوية الشيء، خاماته، وحدوده الهندسية وشكله الظاهر.")
        }

        val prompt = content {
            image(prepared)
            text(contextHint)
        }

        val jsonString = runWithFallback(
            primary = primaryStructuredModel,
            fallback = fallbackStructuredModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("لم يُرجع نموذج الذكاء الاصطناعي أي بيانات.")
        }

        val json = JSONObject(jsonString)
        val insightsArray = json.optJSONArray("practicalInsights")
        val insights = buildList {
            if (insightsArray != null) {
                for (i in 0 until insightsArray.length()) {
                    add(insightsArray.optString(i))
                }
            }
        }.filter { it.isNotBlank() }

        val questionsArray = json.optJSONArray("suggestedQuestions")
        val questions = buildList {
            if (questionsArray != null) {
                for (i in 0 until questionsArray.length()) {
                    add(questionsArray.optString(i))
                }
            }
        }.filter { it.isNotBlank() }

        return DeepAnalysisResult(
            titleAr = json.optString("titleAr", "عنصر محلل"),
            titleEn = json.optString("titleEn", "Analyzed Object"),
            category = json.optString("category", "تصنيف عام"),
            materialAndColors = json.optString("materialAndColors", "غير محدد"),
            boundaryAndGeometry = json.optString("boundaryAndGeometry", "غير محدد"),
            detailedSummary = json.optString("detailedSummary", ""),
            practicalInsights = insights,
            suggestedQuestions = questions
        )
    }

    suspend fun askFollowUp(
        bitmap: Bitmap,
        analysisContext: DeepAnalysisResult?,
        history: List<VisionChatMessage>,
        question: String,
        onStreamingChunk: (String) -> Unit
    ): String {
        val prepared = prepareBitmap(bitmap, maxDim = 800)
        val prompt = content {
            image(prepared)
            if (analysisContext != null) {
                text("ملخص التحليل السابق للصورة: ${analysisContext.titleAr} - ${analysisContext.detailedSummary}")
            }
            if (history.isNotEmpty()) {
                val transcript = history.takeLast(6).joinToString("\n") { msg ->
                    val role = if (msg.isUser) "المستخدم" else "عين العالم"
                    "$role: ${msg.text}"
                }
                text("سجل المحادثة السابقة:\n$transcript")
            }
            text("سؤال المستخدم الجديد (أجب بالعربية بإيجاز ودقة): $question")
        }

        val fullText = runWithFallback(
            primary = primaryChatModel,
            fallback = fallbackChatModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamingChunk(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("تعذر الحصول على إجابة من الذكاء الاصطناعي.")
        }
        return fullText
    }

    private fun prepareBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val largest = max(w, h)
        if (largest <= maxDim) return source
        val scale = maxDim.toFloat() / largest
        val newW = (w * scale).roundToInt().coerceAtLeast(1)
        val newH = (h * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}
