package com.example.service

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.core.firebase.appCheckFailureHint
import com.example.core.firebase.refreshAppCheckTokenOrNull
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.i18n.AppLanguage
import com.example.domain.AiChange
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.V61Translations
import com.example.core.i18n.bcp47Locale
import com.example.data.models.AiAgentMemory
import com.example.service.shiori.ShioriHtmlSanitizer
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.timeout
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

private data class RawActionProposalDto(
    val type: String? = null,
    val day: Int? = null,
    val time: String? = null,
    val title: String? = null,
    val note: String? = null,
    val category: String? = null,
    val amount: Long? = null
)

/**
 * Cloud Gemini agent service backed by Firebase AI Logic (`Firebase.ai`) and App Check.
 * Uses `gemini-helium` by default (ThinkingLevel.LOW) and lets users switch back to
 * `gemini-4-hydrogen` (ThinkingLevel.LOW), paired with automatic transient failover
 * between Helium and Hydrogen, single forced App Check token refresh retry on attestation errors,
 * token streaming, structured JSON schema generation, and multimodal receipt OCR.
 */
@OptIn(kotlinx.coroutines.FlowPreview::class)
object GeminiService {

    private const val TAG = "GeminiService"
    // The answer may take as long as it takes, as long as it keeps coming: a whole booklet is minutes of writing.
    private const val SILENCE_MS = 30_000L
    private const val WHOLE_ANSWER_MS = 300_000L
    private const val MAX_INLINE_IMAGE_BYTES = 18 * 1024 * 1024
    private const val MAX_DECODED_IMAGE_DIM = 1600

    const val HELIUM_MODEL = AiPresetsCatalog.HELIUM_MODEL
    const val HYDROGEN_MODEL = AiPresetsCatalog.HYDROGEN_MODEL
    const val DEFAULT_MODEL = AiPresetsCatalog.DEFAULT_MODEL
    const val MODEL_DISPLAY_NAME = AiPresetsCatalog.MODEL_DISPLAY_NAME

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
        "deadline exceeded"
    )

    private val moshi: Moshi by lazy {
        Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    }
    private val proposalListAdapter by lazy {
        moshi.adapter<List<RawActionProposalDto>>(
            Types.newParameterizedType(List::class.java, RawActionProposalDto::class.java)
        )
    }

    private val structuredItinerarySchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(description = "Brief warm summary of the generated itinerary plan"),
                "items" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "type" to Schema.enumeration(
                                values = listOf("ADD_TIMELINE", "ADD_FOOD", "ADD_CHECKLIST", "ADD_EXPENSE"),
                                description = "Action type to apply to the trip"
                            ),
                            "day" to Schema.integer(description = "1-based trip day index"),
                            "time" to Schema.string(description = "24h HH:mm time string such as 09:30"),
                            "title" to Schema.string(description = "Short activity, restaurant, or item title"),
                            "note" to Schema.string(description = "Practical family accessibility or transit tip"),
                            "category" to Schema.string(description = "Optional meal or expense category"),
                            "amount" to Schema.integer(description = "Estimated yen amount (0 if N/A)")
                        ),
                        optionalProperties = listOf("time", "note", "category", "amount")
                    ),
                    description = "Ordered itinerary, meal, packing, and budget suggestions"
                )
            )
        )
    }

    private val receiptOcrSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "merchant" to Schema.string(description = "Store, restaurant, hotel, or transport vendor name"),
                "totalAmount" to Schema.integer(description = "Total paid amount as integer in local/JPY units"),
                "category" to Schema.enumeration(
                    values = listOf("交通", "宿泊", "飲食", "お土産", "観光", "その他"),
                    description = "Normalized Japanese expense category"
                ),
                "dateText" to Schema.string(description = "Receipt date if visible, or empty"),
                "itemsSummary" to Schema.string(description = "Key purchased line items concisely summarized"),
                "summary" to Schema.string(description = "Friendly localized explanation of scanned receipt")
            ),
            optionalProperties = listOf("dateText", "itemsSummary")
        )
    }

    val RECOMMENDED_MODELS: List<GeminiModelOption> = AiPresetsCatalog.RECOMMENDED_MODELS
    val AI_SHIORI_STYLE_PRESETS: List<AiShioriStylePreset> = AiPresetsCatalog.AI_SHIORI_STYLE_PRESETS

    fun hasValidApiKey(): Boolean = true

    fun normalizeModelName(requested: String? = null): String =
        AiPresetsCatalog.normalizeModelName(requested)

    // Both gemini-helium and gemini-4-hydrogen safely support ThinkingLevel.LOW (Hydrogen rejects MINIMAL with HTTP 400).
    internal fun thinkingLevelFor(@Suppress("UNUSED_PARAMETER") modelName: String): ThinkingLevel = ThinkingLevel.LOW

    fun alternateModelFor(modelName: String): String = AiPresetsCatalog.alternateModelFor(modelName)

    fun redactSecrets(text: String): String {
        var sanitized = text.replace(Regex("(?i)([?&]key=)[^&\\s\"']+"), "$1[REDACTED]")
        sanitized = sanitized.replace(Regex("AIza[0-9A-Za-z_\\-]{20,}"), "[REDACTED_KEY]")
        sanitized = sanitized.replace(Regex("(?i)(Bearer\\s+)[A-Za-z0-9._~+/=-]+"), "$1[REDACTED_TOKEN]")
        return sanitized
    }

    suspend fun fetchAvailableModels(): Result<List<String>> = Result.success(
        RECOMMENDED_MODELS.map { it.id }
    )

    private fun isAppCheckError(e: Exception): Boolean {
        val msg = (e.message ?: e.localizedMessage).orEmpty().lowercase()
        return "app check" in msg || "appcheck" in msg || "token is invalid" in msg
    }

    private fun friendlyAiErrorMessage(e: Exception, language: AppLanguage): String {
        // The library says "Something unexpected happened" and keeps the reason, mostly that there is no signal, behind it.
        val reason = generateSequence<Throwable>(e) { it.cause }.take(6).lastOrNull { it is java.io.IOException } ?: e
        val safeRaw = redactSecrets(reason.localizedMessage ?: reason.message ?: reason.javaClass.name)
        return if (isAppCheckError(e)) {
            val isJa = AppLanguage.resolveEffective(language) == AppLanguage.JA
            "${appCheckFailureHint(isJa)} ($safeRaw)"
        } else {
            safeRaw
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (isAppCheckError(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if (NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primaryModelName: String,
        primaryFactory: () -> GenerativeModel,
        fallbackFactory: () -> GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        val resolvedPrimary = normalizeModelName(primaryModelName)
        val fallbackModel = alternateModelFor(resolvedPrimary)
        val primary by lazy(primaryFactory)
        val fallback by lazy(fallbackFactory)
        var didRefreshAppCheck = false
        try {
            return withTimeout(WHOLE_ANSWER_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $resolvedPrimary fell silent for ${SILENCE_MS}ms; failing over to $fallbackModel", e)
            AppDiagnosticsLog.warn(DiagnosticCategory.AI, "Primary $resolvedPrimary timed out; failing over to $fallbackModel")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isAppCheckError(e) && !didRefreshAppCheck) {
                didRefreshAppCheck = true
                Log.w(TAG, "App Check error detected; forcing token refresh and retrying once.", e)
                AppDiagnosticsLog.warn(DiagnosticCategory.AI, "App Check error; retrying once after forced token refresh")
                val refreshed = refreshAppCheckTokenOrNull(forceRefresh = true)
                if (refreshed != null) {
                    return withTimeout(WHOLE_ANSWER_MS) { block(primary) }
                }
                throw e
            }
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model $resolvedPrimary hit transient error; failing over to $fallbackModel", e)
            AppDiagnosticsLog.warn(DiagnosticCategory.AI, "Transient failure on $resolvedPrimary; failing over to $fallbackModel")
        }
        return withTimeout(WHOLE_ANSWER_MS) { block(fallback) }
    }

    private fun buildGenerativeModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String? = null,
        temperature: Float? = null,
        maxOutputTokens: Int? = null,
        responseSchema: Schema? = null
    ): GenerativeModel {
        val config = generationConfig {
            if (temperature != null) {
                this.temperature = temperature.coerceIn(0.1f, 1.3f)
            }
            if (maxOutputTokens != null) {
                this.maxOutputTokens = maxOutputTokens
            }
            if (responseSchema != null) {
                this.responseMimeType = "application/json"
                this.responseSchema = responseSchema
            }
            this.thinkingConfig = thinkingConfig {
                this.thinkingLevel = level
            }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
            systemInstruction = systemInstructionText?.takeIf { it.isNotBlank() }?.let { txt ->
                content { text(txt) }
            }
        )
    }

    internal fun buildTravelAgentSystemInstruction(
        persona: String,
        planContext: String,
        memories: List<AiAgentMemory>,
        languageTag: String = "ja"
    ): String {
        val memoryText = if (memories.isEmpty()) {
            "No saved family long-term memories yet."
        } else {
            memories.joinToString("\n") { "- [${it.category}] ${it.memoryKey}: ${it.memoryValue}" }
        }
        val responseLanguageInstruction = when (languageTag.lowercase()) {
            "en" -> "Respond concisely and warmly in English (unless the user writes in another language)."
            "zh-cn" -> "Respond concisely and warmly in Simplified Chinese (简体中文)."
            "zh-tw" -> "Respond concisely and warmly in Traditional Chinese (繁體中文)."
            "ko" -> "Respond concisely and warmly in Korean (한국어)."
            "es" -> "Respond concisely and warmly in Spanish (Español)."
            "fr" -> "Respond concisely and warmly in French (Français)."
            "de" -> "Respond concisely and warmly in German (Deutsch)."
            "pt" -> "Respond concisely and warmly in Portuguese (Português)."
            else -> "回答は親しみやすく簡潔な日本語で行ってください（別言語で質問された場合はその言語に合わせてください）。"
        }

        return """
            You are "Tabi-Navi", an intelligent family travel planner AI agent.
            Persona: $persona
            Active trip context:
            $planContext

            Long-term family memories:
            $memoryText

            Guidance:
            - $responseLanguageInstruction
            - Prioritize family safety, kid/elderly accessibility, realistic transit buffers, and practical weather contingencies.
            - The trip context above is what the family has really planned. Answer from it, never repeat a stop that is already there, and say so when something is not planned.
            - Remember previous conversation turns in this session and refine recommendations collaboratively.
            - Each suggestion is shown to the family and only done when they press it, so never say that it is done already.
            - Move or remove a stop only when they ask for it.
            - Whenever you can suggest concrete changes (itinerary stops, packing items, meals, wish spots, expenses, or family preferences),
              append ONE valid JSON array inside <db_actions>...</db_actions> at the very end of your reply:
            <db_actions>
            [
              {"type":"ADD_TIMELINE","day":1,"time":"10:30","title":"Spot name","note":"Details"},
              {"type":"MOVE_TIMELINE","title":"Exact name of a stop that is planned","day":2,"time":"11:00"},
              {"type":"REMOVE_TIMELINE","title":"Exact name of a stop that is planned","day":1},
              {"type":"ADD_CHECKLIST","title":"Packing item"},
              {"type":"ADD_FOOD","day":1,"category":"Lunch","title":"Restaurant","note":"Details"},
              {"type":"ADD_WISH","category":"Sightseeing","title":"Place name","note":"Details"},
              {"type":"ADD_EXPENSE","title":"Ticket estimate","amount":4500,"note":"Per family"},
              {"type":"SAVE_MEMORY","category":"FAMILY_PREFERENCE","title":"Memory key","note":"Value"}
            ]
            </db_actions>
        """.trimIndent()
    }

    private fun decodeBoundedBitmap(imageBase64: String?): Bitmap? {
        if (imageBase64.isNullOrBlank()) return null
        return runCatching {
            val cleaned = imageBase64.substringAfter("base64,", imageBase64)
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            if (bytes.isEmpty() || bytes.size > MAX_INLINE_IMAGE_BYTES) return null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > MAX_DECODED_IMAGE_DIM) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        }.onFailure { ex ->
            Log.e(TAG, "Failed to decode attached image for Gemini vision", ex)
        }.getOrNull()
    }

    /**
     * Streams multi-turn Gemini AI Agent responses token-by-token via Firebase AI Logic with split-timeout failover.
     */
    suspend fun chatWithTravelAgentStream(
        userMessage: String,
        modelName: String = DEFAULT_MODEL,
        persona: String,
        temperature: Float,
        planContext: String,
        memories: List<AiAgentMemory>,
        imageBase64: String? = null,
        chatHistory: List<AiHistoryTurn> = emptyList(),
        languageTag: String = "ja",
        language: AppLanguage = AppLanguage.fromCode(languageTag),
        onPartialText: (String) -> Unit = {}
    ): GeminiReply = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val effectiveTag = strings.language.bcp47Tag.ifBlank { languageTag }
        val systemInstruction = buildTravelAgentSystemInstruction(
            persona = persona,
            planContext = planContext,
            memories = memories,
            languageTag = effectiveTag
        )
        val bitmap = decodeBoundedBitmap(imageBase64)
        val inputContent = content(role = "user") {
            text(userMessage)
            if (bitmap != null) {
                image(bitmap)
            }
        }
        val historyContent: List<Content> = chatHistory
            .filter { it.text.isNotBlank() }
            .takeLast(10)
            .map { turn ->
                content(role = if (turn.isUser) "user" else "model") {
                    text(turn.text.take(2200))
                }
            }

        val resolvedModel = normalizeModelName(modelName)
        try {
            val fullText = runWithFallback(
                primaryModelName = resolvedModel,
                primaryFactory = {
                    buildGenerativeModel(
                        modelName = resolvedModel,
                        level = thinkingLevelFor(resolvedModel),
                        systemInstructionText = systemInstruction,
                        temperature = temperature
                    )
                },
                fallbackFactory = {
                    val altModel = alternateModelFor(resolvedModel)
                    buildGenerativeModel(
                        modelName = altModel,
                        level = thinkingLevelFor(altModel),
                        systemInstructionText = systemInstruction,
                        temperature = temperature
                    )
                }
            ) { model ->
                val accumulated = StringBuilder()
                val stream = if (historyContent.isNotEmpty()) {
                    val chat = model.startChat(history = historyContent)
                    chat.sendMessageStream(inputContent)
                } else {
                    model.generateContentStream(inputContent)
                }
                stream.timeout(SILENCE_MS.milliseconds).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        val visibleText = stripPartialDbActionsBlock(accumulated.toString())
                        if (visibleText.isNotBlank()) {
                            onPartialText(visibleText)
                        }
                    }
                }
                accumulated.toString()
            }
            if (fullText.isBlank()) {
                return@withContext GeminiReply(
                    displayText = strings.services.shioriEmptyErr,
                    proposals = emptyList(),
                    isLiveApi = false,
                    errorMessage = strings.services.shioriEmptyErr
                )
            }
            parseGeminiReply(fullText)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming chat timed out after failover", e)
            AppDiagnosticsLog.warn(DiagnosticCategory.AI, "AI chat timed out after failover")
            GeminiReply(
                displayText = strings.services.aiTimeoutErr,
                proposals = emptyList(),
                isLiveApi = false,
                errorMessage = strings.services.aiTimeoutErr
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI Logic chat failed", e)
            val safeMsg = friendlyAiErrorMessage(e, language)
            AppDiagnosticsLog.error(DiagnosticCategory.AI, "AI chat failed: $safeMsg")
            GeminiReply(
                displayText = strings.services.aiFailErrFmt.format(safeMsg),
                proposals = emptyList(),
                isLiveApi = false,
                errorMessage = safeMsg
            )
        } finally {
            runCatching { bitmap?.recycle() }
        }
    }

    /**
     * Generates a structured JSON itinerary plan via `Schema.obj` and streams chunks into a StringBuilder.
     */
    suspend fun generateStructuredTripPlan(
        tripContext: String,
        daysCount: Int,
        styleHint: String,
        memories: List<AiAgentMemory>,
        language: AppLanguage = AppLanguage.JA,
        modelName: String = DEFAULT_MODEL
    ): Result<Pair<String, List<AiActionProposal>>> = withContext(Dispatchers.IO) {
        val effLang = AppLanguage.resolveEffective(language)
        val strings = AppLocalization.stringsFor(language)
        val systemInstruction = """
            You are Tabi-Navi, an expert family travel itinerary architect.
            Generate a practical ${daysCount.coerceIn(1, 7)}-day family trip plan in ${effLang.nativeLabel}.
            Fill the gaps of what is already planned and never repeat a stop that is there.
            Keep transit realistic, include child/senior rest breaks, meals, packing essentials, and budget estimates.
        """.trimIndent()
        val memSummary = memories.joinToString("; ") { "${it.memoryKey}=${it.memoryValue}" }.ifBlank { "None" }
        val userPrompt = """
            [TRIP CONTEXT]
            $tripContext

            [FAMILY MEMORIES]
            $memSummary

            [REQUESTED STYLE / FOCUS]
            ${styleHint.ifBlank { "Balanced family sightseeing, local meals, and relaxed transit pace" }}
        """.trimIndent()

        val resolvedModel = normalizeModelName(modelName)
        try {
            val jsonStr = runWithFallback(
                primaryModelName = resolvedModel,
                primaryFactory = {
                    buildGenerativeModel(
                        modelName = resolvedModel,
                        level = thinkingLevelFor(resolvedModel),
                        systemInstructionText = systemInstruction,
                        temperature = 0.65f,
                        maxOutputTokens = 16384,
                        responseSchema = structuredItinerarySchema
                    )
                },
                fallbackFactory = {
                    val altModel = alternateModelFor(resolvedModel)
                    buildGenerativeModel(
                        modelName = altModel,
                        level = thinkingLevelFor(altModel),
                        systemInstructionText = systemInstruction,
                        temperature = 0.65f,
                        maxOutputTokens = 16384,
                        responseSchema = structuredItinerarySchema
                    )
                }
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(userPrompt).timeout(SILENCE_MS.milliseconds).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonStr.isBlank()) {
                return@withContext Result.failure(IllegalStateException(strings.services.shioriEmptyErr))
            }
            Result.success(parseStructuredItineraryJson(jsonStr))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Structured itinerary JSON timed out", e)
            Result.failure(IllegalStateException(strings.services.aiTimeoutErr))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Structured itinerary JSON failed", e)
            Result.failure(IllegalStateException(friendlyAiErrorMessage(e, language)))
        }
    }

    /**
     * Extracts receipt merchant, total yen, expense category, and summary from a receipt photo via Vision + JSON Schema.
     */
    suspend fun analyzeReceiptImage(
        imageBase64: String,
        tripContext: String,
        language: AppLanguage = AppLanguage.JA,
        modelName: String = DEFAULT_MODEL
    ): Result<Pair<String, AiActionProposal>> = withContext(Dispatchers.IO) {
        val effLang = AppLanguage.resolveEffective(language)
        val strings = AppLocalization.stringsFor(language)
        val bitmap = decodeBoundedBitmap(imageBase64)
            ?: return@withContext Result.failure(IllegalArgumentException(strings.services.shioriEmptyErr))

        val promptContent = content(role = "user") {
            image(bitmap)
            text(
                """
                    Analyze this receipt photo for the family travel expense log.
                    Write the "summary" field in ${effLang.nativeLabel}.
                    Trip context: $tripContext
                """.trimIndent()
            )
        }
        val resolvedModel = normalizeModelName(modelName)
        try {
            val jsonStr = runWithFallback(
                primaryModelName = resolvedModel,
                primaryFactory = {
                    buildGenerativeModel(
                        modelName = resolvedModel,
                        level = thinkingLevelFor(resolvedModel),
                        temperature = 0.2f,
                        maxOutputTokens = 16384,
                        responseSchema = receiptOcrSchema
                    )
                },
                fallbackFactory = {
                    val altModel = alternateModelFor(resolvedModel)
                    buildGenerativeModel(
                        modelName = altModel,
                        level = thinkingLevelFor(altModel),
                        temperature = 0.2f,
                        maxOutputTokens = 16384,
                        responseSchema = receiptOcrSchema
                    )
                }
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).timeout(SILENCE_MS.milliseconds).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonStr.isBlank()) {
                return@withContext Result.failure(IllegalStateException(strings.services.shioriEmptyErr))
            }
            Result.success(parseReceiptOcrJson(jsonStr))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Receipt OCR timed out", e)
            Result.failure(IllegalStateException(strings.services.aiTimeoutErr))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Receipt OCR failed", e)
            Result.failure(IllegalStateException(friendlyAiErrorMessage(e, language)))
        } finally {
            runCatching { bitmap.recycle() }
        }
    }

    internal fun parseStructuredItineraryJson(jsonStr: String): Pair<String, List<AiActionProposal>> {
        val root = Json.parseToJsonElement(jsonStr) as? JsonObject ?: JsonObject(emptyMap())
        val summary = root["summary"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val arr = root["items"] as? JsonArray
        val proposals = mutableListOf<AiActionProposal>()
        if (arr != null) {
            for (elem in arr) {
                val obj = elem as? JsonObject ?: continue
                val title = obj["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (title.isBlank()) continue
                proposals.add(
                    AiActionProposal(
                        type = obj["type"]?.jsonPrimitive?.contentOrNull?.ifBlank { "ADD_TIMELINE" } ?: "ADD_TIMELINE",
                        day = (obj["day"]?.jsonPrimitive?.intOrNull ?: 1).coerceAtLeast(1),
                        time = obj["time"]?.jsonPrimitive?.contentOrNull?.ifBlank { "10:00" } ?: "10:00",
                        title = title,
                        note = obj["note"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                        category = obj["category"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                        amount = (obj["amount"]?.jsonPrimitive?.longOrNull ?: 0L).coerceAtLeast(0L)
                    )
                )
            }
        }
        return summary.ifBlank { "Structured itinerary (${proposals.size} items)" } to proposals
    }

    internal fun parseReceiptOcrJson(jsonStr: String): Pair<String, AiActionProposal> {
        val root = Json.parseToJsonElement(jsonStr) as? JsonObject ?: JsonObject(emptyMap())
        val merchant = root["merchant"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "Receipt" }
        val amount = (root["totalAmount"]?.jsonPrimitive?.longOrNull ?: 0L).coerceAtLeast(0L)
        val rawCategory = root["category"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "その他" }
        val category = V61Translations.normalizeExpenseCategory(rawCategory)
        val dateText = root["dateText"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val itemsSummary = root["itemsSummary"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val summary = root["summary"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { "$merchant ($category) ¥$amount" }
        val note = listOf(dateText, itemsSummary).filter { it.isNotBlank() }.joinToString(" · ")
        return summary to AiActionProposal(
            type = "ADD_EXPENSE",
            day = 1,
            time = "12:00",
            title = merchant,
            note = note,
            category = category,
            amount = amount
        )
    }

    /**
     * Unary chat wrapper used by the local Web Companion SPA endpoint.
     */
    suspend fun chatWithTravelAgent(
        userMessage: String,
        modelName: String,
        persona: String,
        temperature: Float,
        planContext: String,
        memories: List<AiAgentMemory>,
        imageBase64: String? = null,
        language: AppLanguage = AppLanguage.JA
    ): GeminiReply = chatWithTravelAgentStream(
        userMessage = userMessage,
        modelName = modelName,
        persona = persona,
        temperature = temperature,
        planContext = planContext,
        memories = memories,
        imageBase64 = imageBase64,
        languageTag = AppLocalization.stringsFor(language).language.bcp47Tag.ifBlank { "ja" },
        language = language
    )

    suspend fun generatePlanScript(
        snapshot: PlanScriptSnapshot,
        instruction: String,
        modelName: String = DEFAULT_MODEL,
        temperature: Float = 0.25f,
        language: AppLanguage = AppLanguage.JA
    ): Result<String> = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val prompt = PlanScriptEngine.buildExternalAiPromptTemplate(snapshot, instruction)
        val resolvedModel = normalizeModelName(modelName)
        try {
            val rawOut = runWithFallback(
                primaryModelName = resolvedModel,
                primaryFactory = {
                    buildGenerativeModel(
                        modelName = resolvedModel,
                        level = thinkingLevelFor(resolvedModel),
                        temperature = temperature.coerceIn(0.05f, 0.9f),
                        maxOutputTokens = 32768
                    )
                },
                fallbackFactory = {
                    val altModel = alternateModelFor(resolvedModel)
                    buildGenerativeModel(
                        modelName = altModel,
                        level = thinkingLevelFor(altModel),
                        temperature = temperature.coerceIn(0.05f, 0.9f),
                        maxOutputTokens = 32768
                    )
                }
            ) { model ->
                val buf = StringBuilder()
                model.generateContentStream(prompt).timeout(SILENCE_MS.milliseconds).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
            val extracted = PlanScriptEngine.extractPlanScriptJson(rawOut)
                ?: return@withContext Result.failure(IllegalStateException(strings.services.shioriEmptyErr))
            Result.success(extracted)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Plan script generation timed out", e)
            Result.failure(IllegalStateException(strings.services.aiTimeoutErr))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Plan script generation failed", e)
            Result.failure(IllegalStateException(friendlyAiErrorMessage(e, language)))
        }
    }

    suspend fun generateCodedShioriHtml(
        tripContext: String,
        stylePrompt: String,
        paperSizeLabel: String = "A4 portrait",
        inkSaver: Boolean = false,
        modelName: String = DEFAULT_MODEL,
        temperature: Float = 0.65f,
        language: AppLanguage = AppLanguage.JA
    ): AiCodedShioriResult = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val htmlLang = strings.bcp47Locale().toLanguageTag()
        val targetLangName = strings.language.nativeLabel
        val systemInstruction = """
            You are an expert print publication designer and front-end HTML5/CSS3/SVG craftsman.
            Without any external image generation, write a single self-contained, print-ready HTML5 + embedded <style> CSS3 + inline <svg> travel booklet file in $targetLangName.

            [STRICT RULES]
            1. Output ONLY complete HTML starting with <!DOCTYPE html><html lang="$htmlLang">...</html> (no commentary outside HTML).
            2. Strictly forbid <script>, inline event attributes (onclick etc.), <iframe>, external URLs (no http/https images, web fonts, or CDNs). Fully offline self-contained code.
            3. Never use raw Unicode emojis; render cover artwork, dividers, icons, and budget charts as crisp inline <svg viewBox="...">.
            4. Include @page { size: $paperSizeLabel; margin: 11mm; }, @media print { * { -webkit-print-color-adjust: exact; print-color-adjust: exact; } }, and break-inside: avoid so printing never splits cards awkwardly.
            5. Ink-Saver Mode: ${if (inkSaver) "ON (use clean white background, crisp hairlines, high-contrast line-art SVGs suitable for B&W laser printers)" else "OFF (use rich booklet color palette, gradients, and layered inline SVG graphics)"}.
            6. Incorporate all provided real trip records (timeline, packing, meals, budget, members, meetup points, notes, bingo) faithfully without inventing fake items.
            7. All headings, labels, and captions MUST be written in $targetLangName.
        """.trimIndent()

        val userPrompt = """
            Write the print-ready HTML/CSS/SVG travel booklet in $targetLangName using the trip data and design notes below.

            [DESIGN DIRECTION]
            ${stylePrompt.ifBlank { "Editorial magazine layout with inline SVG cover graphic, daily timeline, budget bars, packing checklist, and emergency contacts." }}

            [TRIP DATA]
            $tripContext
        """.trimIndent()

        callGeminiForHtmlCode(
            systemInstruction = systemInstruction,
            userPrompt = userPrompt,
            temperature = temperature,
            successSummary = strings.services.shioriGeneratedOk,
            language = language,
            modelName = modelName
        )
    }

    suspend fun refineCodedShioriHtml(
        currentHtml: String,
        refinementPrompt: String,
        tripContext: String,
        modelName: String = DEFAULT_MODEL,
        temperature: Float = 0.5f,
        language: AppLanguage = AppLanguage.JA
    ): AiCodedShioriResult = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val htmlLang = strings.bcp47Locale().toLanguageTag()
        val targetLangName = strings.language.nativeLabel
        val trimmedCurrent = currentHtml.take(200_000)

        val systemInstruction = """
            You are an expert print designer and HTML/CSS/SVG engineer.
            Upgrade and refine the existing travel booklet HTML code according to the user's instructions, keeping all copy in $targetLangName.

            [STRICT RULES]
            1. Output ONLY complete revised <!DOCTYPE html><html lang="$htmlLang">...</html> code.
            2. Strictly forbid <script>, inline JS event attributes, <iframe>, external URLs, and raw Unicode emojis.
            3. Preserve @page, @media print, and break-inside: avoid rules for crisp printing.
            4. Keep all real trip records intact while upgrading layout, typography, SVG graphics, colors, and spacing as requested.
        """.trimIndent()

        val userPrompt = """
            [REFINEMENT REQUEST]
            $refinementPrompt

            [TRIP DATA REFERENCE]
            ${tripContext.take(4000)}

            [CURRENT HTML/CSS/SVG CODE]
            $trimmedCurrent
        """.trimIndent()

        callGeminiForHtmlCode(
            systemInstruction = systemInstruction,
            userPrompt = userPrompt,
            temperature = temperature,
            successSummary = strings.services.shioriRefinedOk,
            language = language,
            modelName = modelName
        )
    }

    private suspend fun callGeminiForHtmlCode(
        systemInstruction: String,
        userPrompt: String,
        temperature: Float,
        successSummary: String,
        language: AppLanguage = AppLanguage.JA,
        modelName: String = DEFAULT_MODEL
    ): AiCodedShioriResult {
        val strings = AppLocalization.stringsFor(language)
        val resolvedModel = normalizeModelName(modelName)
        return try {
            val fullText = runWithFallback(
                primaryModelName = resolvedModel,
                primaryFactory = {
                    buildGenerativeModel(
                        modelName = resolvedModel,
                        level = thinkingLevelFor(resolvedModel),
                        systemInstructionText = systemInstruction,
                        temperature = temperature.coerceIn(0.1f, 1.2f),
                        maxOutputTokens = 32768
                    )
                },
                fallbackFactory = {
                    val altModel = alternateModelFor(resolvedModel)
                    buildGenerativeModel(
                        modelName = altModel,
                        level = thinkingLevelFor(altModel),
                        systemInstructionText = systemInstruction,
                        temperature = temperature.coerceIn(0.1f, 1.2f),
                        maxOutputTokens = 32768
                    )
                }
            ) { model ->
                val buf = StringBuilder()
                model.generateContentStream(userPrompt).timeout(SILENCE_MS.milliseconds).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
            if (fullText.isBlank()) {
                return AiCodedShioriResult(
                    html = "",
                    summary = "",
                    isLiveApi = false,
                    errorMessage = strings.services.shioriEmptyErr
                )
            }
            val sanitizedHtml = ShioriHtmlSanitizer.sanitize(fullText, language = language)
            AiCodedShioriResult(
                html = sanitizedHtml,
                summary = successSummary,
                isLiveApi = true,
                errorMessage = null
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI coded shiori generation timed out", e)
            AppDiagnosticsLog.warn(DiagnosticCategory.SHIORI, "AI coded shiori timed out after failover")
            AiCodedShioriResult(
                html = "",
                summary = "",
                isLiveApi = false,
                errorMessage = strings.services.shioriTimeoutErr
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI coded shiori generation failed", e)
            val safeMsg = friendlyAiErrorMessage(e, language)
            AppDiagnosticsLog.error(DiagnosticCategory.SHIORI, "AI coded shiori failed: $safeMsg")
            AiCodedShioriResult(
                html = "",
                summary = "",
                isLiveApi = false,
                errorMessage = strings.services.shioriFailErrFmt.format(safeMsg)
            )
        }
    }

    internal fun stripPartialDbActionsBlock(rawText: String): String {
        val openIdx = rawText.indexOf("<db_actions>")
        return if (openIdx >= 0) rawText.substring(0, openIdx).trim() else rawText.trim()
    }

    fun parseGeminiReply(rawText: String): GeminiReply {
        val regex = Regex("<db_actions>\\s*(\\[.*?])\\s*</db_actions>", setOf(RegexOption.DOT_MATCHES_ALL))
        val match = regex.find(rawText)
        val cleanText = if (match != null) rawText.replace(match.value, "").trim() else rawText.trim()

        val proposals = mutableListOf<AiActionProposal>()
        if (match != null) {
            runCatching {
                val parsed = proposalListAdapter.fromJson(match.groupValues[1]).orEmpty()
                parsed.forEach { dto ->
                    val title = dto.title?.trim().orEmpty()
                    if (title.isNotEmpty()) {
                        proposals.add(
                            AiActionProposal(
                                type = dto.type?.trim().orEmpty().ifBlank { "ADD_WISH" },
                                day = dto.day?.coerceAtLeast(1) ?: AiChange.dayWhenNotSaid(dto.type),
                                time = dto.time?.trim().orEmpty().ifBlank { AiChange.timeWhenNotSaid(dto.type) },
                                title = title,
                                note = dto.note?.trim().orEmpty(),
                                category = dto.category?.trim().orEmpty(),
                                amount = (dto.amount ?: 0L).coerceAtLeast(0L)
                            )
                        )
                    }
                }
            }
        }
        return GeminiReply(displayText = cleanText, proposals = proposals, isLiveApi = true)
    }
}
