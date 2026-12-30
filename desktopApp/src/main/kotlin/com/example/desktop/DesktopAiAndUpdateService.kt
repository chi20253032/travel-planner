package com.example.desktop

import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.V61Translations
import com.example.core.platform.fmt
import com.example.core.platform.platformHttpGetText
import com.example.data.models.AiAgentMemory
import com.example.data.models.TravelPlan
import com.example.service.AiActionProposal
import com.example.service.AiCodedShioriResult
import com.example.service.AiHistoryTurn
import com.example.service.AiPresetsCatalog
import com.example.service.GeminiReply
import com.example.service.GitHubReleaseInfo
import com.example.service.shiori.ShioriHtmlSanitizer
import com.example.service.shiori.ShioriPaperSize
import com.example.service.shiori.ShioriPrintBookletEngine
import com.example.service.shiori.ShioriPrintOptions
import com.example.service.shiori.ShioriTripSnapshot
import com.example.shared.AppBuildInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI

private class DesktopGeminiHttpException(
    val statusCode: Int,
    override val message: String
) : Exception(message)

object DesktopAiAndUpdateService {

    private const val PRIMARY_MODEL = AiPresetsCatalog.DEFAULT_MODEL
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    private const val WHOLE_ANSWER_MS = 300_000L

    private val jsonParser = Json { ignoreUnknownKeys = true }

    fun hasConfiguredGeminiKey(): Boolean = resolveGeminiApiKey().isNotBlank()

    private fun resolveGeminiApiKey(): String =
        (System.getenv("GEMINI_API_KEY") ?: System.getProperty("GEMINI_API_KEY")).orEmpty().trim()

    suspend fun fetchLatestGitHubRelease(): Result<GitHubReleaseInfo> {
        val url = "https://api.github.com/repos/${AppBuildInfo.GITHUB_OWNER}/${AppBuildInfo.GITHUB_REPO}/releases/latest"
        return platformHttpGetText(url, "FamilyTravelPlanner/${AppBuildInfo.APP_VERSION_NAME}").map { (code, body) ->
            if (code !in 200..299) {
                error("GitHub Releases HTTP $code")
            }
            val obj = jsonParser.parseToJsonElement(body).jsonObject
            val tagName = obj["tag_name"]?.jsonPrimitive?.content.orEmpty()
            val cleanVer = tagName.trimStart('v', 'V').ifBlank { AppBuildInfo.APP_VERSION_NAME }
            val assets = obj["assets"]?.jsonArray.orEmpty().mapNotNull { it as? JsonObject }
            val winAsset = assets.firstOrNull {
                val n = it["name"]?.jsonPrimitive?.content.orEmpty().lowercase()
                n.endsWith(".exe") || n.endsWith(".zip")
            } ?: assets.firstOrNull {
                it["name"]?.jsonPrimitive?.content.orEmpty().lowercase().endsWith(".apk")
            } ?: assets.firstOrNull()

            val assetName = winAsset?.get("name")?.jsonPrimitive?.content.orEmpty()
            val shaAsset = assets.firstOrNull {
                val n = it["name"]?.jsonPrimitive?.content.orEmpty()
                n == "$assetName.sha256" || n.endsWith(".sha256")
            }
            GitHubReleaseInfo(
                tagName = tagName.ifBlank { "v$cleanVer" },
                versionName = cleanVer,
                releaseTitle = obj["name"]?.jsonPrimitive?.content.orEmpty().ifBlank { tagName },
                releaseNotes = obj["body"]?.jsonPrimitive?.content.orEmpty(),
                htmlUrl = obj["html_url"]?.jsonPrimitive?.content.orEmpty()
                    .ifBlank { "https://github.com/${AppBuildInfo.GITHUB_OWNER}/${AppBuildInfo.GITHUB_REPO}/releases" },
                publishedAt = obj["published_at"]?.jsonPrimitive?.content.orEmpty(),
                apkDownloadUrl = winAsset?.get("browser_download_url")?.jsonPrimitive?.content.orEmpty(),
                apkFileName = assetName,
                apkSizeBytes = winAsset?.get("size")?.jsonPrimitive?.longOrNull ?: 0L,
                sha256DownloadUrl = shaAsset?.get("browser_download_url")?.jsonPrimitive?.content
            )
        }
    }

    private fun isTransientFailure(e: Exception): Boolean = when (e) {
        is SocketTimeoutException -> true
        is IOException -> true
        is DesktopGeminiHttpException -> e.statusCode in setOf(429, 503, 504)
        else -> {
            val msg = e.message.orEmpty().lowercase()
            !Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg) &&
                (Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) || "overloaded" in msg || "quota" in msg || "timeout" in msg)
        }
    }

    private suspend fun <T> runWithFailover(
        primaryModel: String = PRIMARY_MODEL,
        block: suspend (model: String, thinkingLevel: String, timeoutMs: Long) -> T
    ): T {
        val resolvedPrimary = AiPresetsCatalog.normalizeModelName(primaryModel)
        val alternateModel = AiPresetsCatalog.alternateModelFor(resolvedPrimary)
        try {
            // The answer may take as long as it takes, as long as it keeps coming: a whole booklet is minutes of writing.
            return withTimeout(WHOLE_ANSWER_MS) {
                block(resolvedPrimary, "LOW", PRIMARY_TIMEOUT_MS)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            AppDiagnosticsLog.warn(DiagnosticCategory.AI, "Desktop primary $resolvedPrimary timed out; failing over to $alternateModel")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            AppDiagnosticsLog.warn(DiagnosticCategory.AI, "Desktop primary $resolvedPrimary transient error; failing over to $alternateModel")
        }
        return withTimeout(WHOLE_ANSWER_MS) {
            block(alternateModel, "LOW", FALLBACK_TIMEOUT_MS)
        }
    }

    suspend fun chatWithConcierge(
        prompt: String,
        tripBrief: String,
        persona: String,
        temperature: Float,
        memories: List<AiAgentMemory>,
        language: AppLanguage,
        imageBase64: String? = null,
        chatHistory: List<AiHistoryTurn> = emptyList(),
        modelName: String = PRIMARY_MODEL,
        onPartialText: (String) -> Unit = {}
    ): GeminiReply = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val apiKey = resolveGeminiApiKey()
        if (apiKey.isBlank()) {
            val err = "GEMINI_API_KEY environment variable is not configured for Desktop live Gemini requests."
            return@withContext GeminiReply(
                displayText = err,
                proposals = emptyList(),
                isLiveApi = false,
                errorMessage = err
            )
        }

        val eff = AppLanguage.resolveEffective(language)
        val systemText = buildString {
            appendLine("You are Tabi-Navi ($persona), a warm family travel planner AI.")
            appendLine("Respond concisely in ${eff.nativeLabel}.")
            appendLine("What is known about the trip:")
            appendLine(tripBrief)
            if (memories.isNotEmpty()) {
                appendLine("Family notes: ${memories.joinToString { "${it.memoryKey}:${it.memoryValue}" }}")
            }
            appendLine("Answer from the trip above, never repeat a stop that is already there, and say so when something is not planned.")
            appendLine("Types: ADD_TIMELINE, ADD_CHECKLIST, ADD_FOOD, ADD_WISH, ADD_EXPENSE, SAVE_MEMORY, and only when the family asks for it MOVE_TIMELINE (exact name in title, new day and time) or REMOVE_TIMELINE (exact name in title, its day). They are shown as suggestions; never say that they are done.")
            appendLine("Optionally append ONE JSON array inside <db_actions>...</db_actions> at the end:")
            appendLine("<db_actions>[{\"type\":\"ADD_TIMELINE\",\"day\":1,\"time\":\"10:30\",\"title\":\"Spot\",\"note\":\"Details\"}]</db_actions>")
        }

        val contentsArray = buildJsonArray {
            chatHistory.filter { it.text.isNotBlank() }.takeLast(10).forEach { turn ->
                add(buildJsonObject {
                    put("role", if (turn.isUser) "user" else "model")
                    put("parts", buildJsonArray { add(buildJsonObject { put("text", turn.text.take(2200)) }) })
                })
            }
            add(buildJsonObject {
                put("role", "user")
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", prompt) })
                    val cleanB64 = imageBase64?.substringAfter("base64,", imageBase64)?.trim().orEmpty()
                    if (cleanB64.isNotBlank()) {
                        val mime = if (imageBase64?.contains("image/png", ignoreCase = true) == true) "image/png" else "image/jpeg"
                        add(buildJsonObject {
                            put("inlineData", buildJsonObject {
                                put("mimeType", mime)
                                put("data", cleanB64)
                            })
                        })
                    }
                })
            })
        }

        try {
            val fullText = runWithFailover(primaryModel = modelName) { model, thinkingLevel, timeoutMs ->
                val payload = buildJsonObject {
                    put("systemInstruction", buildJsonObject {
                        put("parts", buildJsonArray { add(buildJsonObject { put("text", systemText) }) })
                    })
                    put("contents", contentsArray)
                    put("generationConfig", buildJsonObject {
                        put("temperature", temperature.toDouble().coerceIn(0.1, 1.3))
                        put("thinkingConfig", buildJsonObject {
                            put("thinkingLevel", thinkingLevel)
                        })
                    })
                }.toString()
                streamGeminiSse(apiKey, model, payload, timeoutMs.toInt()) { accumulated ->
                    val visible = stripPartialDbActionsBlock(accumulated)
                    if (visible.isNotBlank()) onPartialText(visible)
                }
            }
            if (fullText.isBlank()) {
                GeminiReply(
                    displayText = strings.services.shioriEmptyErr,
                    proposals = emptyList(),
                    isLiveApi = false,
                    errorMessage = strings.services.shioriEmptyErr
                )
            } else {
                parseActionBlock(fullText, isLiveApi = true)
            }
        } catch (e: TimeoutCancellationException) {
            GeminiReply(
                displayText = strings.services.aiTimeoutErr,
                proposals = emptyList(),
                isLiveApi = false,
                errorMessage = strings.services.aiTimeoutErr
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val safe = redactKey(e.message ?: "Desktop Gemini request failed")
            AppDiagnosticsLog.error(DiagnosticCategory.AI, "Desktop Gemini error: $safe")
            GeminiReply(
                displayText = strings.services.aiFailErrFmt.fmt(safe),
                proposals = emptyList(),
                isLiveApi = false,
                errorMessage = safe
            )
        }
    }

    suspend fun generateStructuredTripPlan(
        tripContext: String,
        daysCount: Int,
        styleHint: String,
        memories: List<AiAgentMemory>,
        language: AppLanguage,
        modelName: String = PRIMARY_MODEL
    ): Result<Pair<String, List<AiActionProposal>>> = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val apiKey = resolveGeminiApiKey()
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("GEMINI_API_KEY is not configured for Desktop JSON planning.")
            )
        }
        val eff = AppLanguage.resolveEffective(language)
        val memText = memories.joinToString("; ") { "${it.memoryKey}=${it.memoryValue}" }.ifBlank { "None" }
        val schema = buildJsonObject {
            put("type", "OBJECT")
            put("properties", buildJsonObject {
                put("summary", buildJsonObject { put("type", "STRING") })
                put("items", buildJsonObject {
                    put("type", "ARRAY")
                    put("items", buildJsonObject {
                        put("type", "OBJECT")
                        put("properties", buildJsonObject {
                            put("type", buildJsonObject {
                                put("type", "STRING")
                                put("enum", buildJsonArray {
                                    add(kotlinx.serialization.json.JsonPrimitive("ADD_TIMELINE"))
                                    add(kotlinx.serialization.json.JsonPrimitive("ADD_FOOD"))
                                    add(kotlinx.serialization.json.JsonPrimitive("ADD_CHECKLIST"))
                                    add(kotlinx.serialization.json.JsonPrimitive("ADD_EXPENSE"))
                                })
                            })
                            put("day", buildJsonObject { put("type", "INTEGER") })
                            put("time", buildJsonObject { put("type", "STRING") })
                            put("title", buildJsonObject { put("type", "STRING") })
                            put("note", buildJsonObject { put("type", "STRING") })
                            put("category", buildJsonObject { put("type", "STRING") })
                            put("amount", buildJsonObject { put("type", "INTEGER") })
                        })
                        put("required", buildJsonArray {
                            add(kotlinx.serialization.json.JsonPrimitive("type"))
                            add(kotlinx.serialization.json.JsonPrimitive("day"))
                            add(kotlinx.serialization.json.JsonPrimitive("title"))
                        })
                    })
                })
            })
            put("required", buildJsonArray {
                add(kotlinx.serialization.json.JsonPrimitive("summary"))
                add(kotlinx.serialization.json.JsonPrimitive("items"))
            })
        }
        try {
            val rawJson = runWithFailover(primaryModel = modelName) { model, thinkingLevel, timeoutMs ->
                val payload = buildJsonObject {
                    put("contents", buildJsonArray {
                        add(buildJsonObject {
                            put("role", "user")
                            put("parts", buildJsonArray {
                                add(buildJsonObject {
                                    put("text", """
                                        Create a ${daysCount.coerceIn(1, 7)}-day family travel itinerary in ${eff.nativeLabel}.
                                        Fill the gaps of what is already planned and never repeat a stop that is there.
                                        Context: $tripContext
                                        Memories: $memText
                                        Style: ${styleHint.ifBlank { "Balanced family sightseeing & rest stops" }}
                                    """.trimIndent())
                                })
                            })
                        })
                    })
                    put("generationConfig", buildJsonObject {
                        put("temperature", 0.65)
                        put("maxOutputTokens", 16384)
                        put("responseMimeType", "application/json")
                        put("responseSchema", schema)
                        put("thinkingConfig", buildJsonObject { put("thinkingLevel", thinkingLevel) })
                    })
                }.toString()
                streamGeminiSse(apiKey, model, payload, timeoutMs.toInt()) {}
            }
            if (rawJson.isBlank()) {
                return@withContext Result.failure(IllegalStateException(strings.services.shioriEmptyErr))
            }
            Result.success(parseStructuredItineraryJson(rawJson))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(redactKey(e.message ?: strings.services.aiTimeoutErr)))
        }
    }

    suspend fun analyzeReceiptImage(
        imageBase64: String,
        tripContext: String,
        language: AppLanguage,
        modelName: String = PRIMARY_MODEL
    ): Result<Pair<String, AiActionProposal>> = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val apiKey = resolveGeminiApiKey()
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("GEMINI_API_KEY is not configured for Desktop Receipt OCR.")
            )
        }
        val cleanB64 = imageBase64.substringAfter("base64,", imageBase64).trim()
        if (cleanB64.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException(strings.services.shioriEmptyErr))
        }
        val eff = AppLanguage.resolveEffective(language)
        val mime = if (imageBase64.contains("image/png", ignoreCase = true)) "image/png" else "image/jpeg"
        val schema = buildJsonObject {
            put("type", "OBJECT")
            put("properties", buildJsonObject {
                put("merchant", buildJsonObject { put("type", "STRING") })
                put("totalAmount", buildJsonObject { put("type", "INTEGER") })
                put("category", buildJsonObject {
                    put("type", "STRING")
                    put("enum", buildJsonArray {
                        listOf("交通", "宿泊", "飲食", "お土産", "観光", "その他").forEach {
                            add(kotlinx.serialization.json.JsonPrimitive(it))
                        }
                    })
                })
                put("dateText", buildJsonObject { put("type", "STRING") })
                put("itemsSummary", buildJsonObject { put("type", "STRING") })
                put("summary", buildJsonObject { put("type", "STRING") })
            })
            put("required", buildJsonArray {
                add(kotlinx.serialization.json.JsonPrimitive("merchant"))
                add(kotlinx.serialization.json.JsonPrimitive("totalAmount"))
                add(kotlinx.serialization.json.JsonPrimitive("category"))
                add(kotlinx.serialization.json.JsonPrimitive("summary"))
            })
        }
        try {
            val rawJson = runWithFailover(primaryModel = modelName) { model, thinkingLevel, timeoutMs ->
                val payload = buildJsonObject {
                    put("contents", buildJsonArray {
                        add(buildJsonObject {
                            put("role", "user")
                            put("parts", buildJsonArray {
                                add(buildJsonObject {
                                    put("inlineData", buildJsonObject {
                                        put("mimeType", mime)
                                        put("data", cleanB64)
                                    })
                                })
                                add(buildJsonObject {
                                    put("text", "Extract receipt details and summarize in ${eff.nativeLabel}. Context: $tripContext")
                                })
                            })
                        })
                    })
                    put("generationConfig", buildJsonObject {
                        put("temperature", 0.2)
                        put("maxOutputTokens", 16384)
                        put("responseMimeType", "application/json")
                        put("responseSchema", schema)
                        put("thinkingConfig", buildJsonObject { put("thinkingLevel", thinkingLevel) })
                    })
                }.toString()
                streamGeminiSse(apiKey, model, payload, timeoutMs.toInt()) {}
            }
            if (rawJson.isBlank()) {
                return@withContext Result.failure(IllegalStateException(strings.services.shioriEmptyErr))
            }
            Result.success(parseReceiptOcrJson(rawJson))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(redactKey(e.message ?: "Receipt OCR failed")))
        }
    }

    private fun streamGeminiSse(
        apiKey: String,
        model: String,
        payloadJson: String,
        readTimeoutMs: Int,
        onChunkAccumulated: (String) -> Unit
    ): String {
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:streamGenerateContent?alt=sse"
        val conn = (URI(endpoint).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            this.readTimeout = readTimeoutMs.coerceAtLeast(1_000)
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            conn.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(payloadJson) }
            val status = conn.responseCode
            if (status !in 200..299) {
                val errBody = runCatching { conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } }.getOrNull().orEmpty()
                throw DesktopGeminiHttpException(status, "Gemini HTTP $status: ${errBody.take(240)}")
            }
            val accumulated = StringBuilder()
            conn.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    if (!line.startsWith("data:")) return@forEach
                    val jsonPayload = line.removePrefix("data:").trim()
                    if (jsonPayload.isBlank() || jsonPayload == "[DONE]") return@forEach
                    val root = runCatching { jsonParser.parseToJsonElement(jsonPayload).jsonObject }.getOrNull() ?: return@forEach
                    val parts = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                        ?.get("content")?.jsonObject?.get("parts")?.jsonArray.orEmpty()
                    parts.forEach { partEl ->
                        val piece = partEl.jsonObject["text"]?.jsonPrimitive?.content.orEmpty()
                        if (piece.isNotEmpty()) {
                            accumulated.append(piece)
                            onChunkAccumulated(accumulated.toString())
                        }
                    }
                }
            }
            return accumulated.toString()
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseStructuredItineraryJson(jsonStr: String): Pair<String, List<AiActionProposal>> {
        val root = jsonParser.parseToJsonElement(jsonStr).jsonObject
        val summary = root["summary"]?.jsonPrimitive?.content?.trim().orEmpty()
        val arr = root["items"]?.jsonArray.orEmpty()
        val proposals = mutableListOf<AiActionProposal>()
        arr.forEach { el ->
            val o = el.jsonObject
            val title = o["title"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (title.isNotEmpty()) {
                proposals.add(
                    AiActionProposal(
                        type = o["type"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "ADD_TIMELINE" },
                        day = (o["day"]?.jsonPrimitive?.intOrNull ?: 1).coerceAtLeast(1),
                        time = o["time"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "10:00" },
                        title = title,
                        note = o["note"]?.jsonPrimitive?.content?.trim().orEmpty(),
                        category = o["category"]?.jsonPrimitive?.content?.trim().orEmpty(),
                        amount = (o["amount"]?.jsonPrimitive?.longOrNull ?: 0L).coerceAtLeast(0L)
                    )
                )
            }
        }
        return summary.ifBlank { "Structured itinerary (${proposals.size} items)" } to proposals
    }

    internal fun parseReceiptOcrJson(jsonStr: String): Pair<String, AiActionProposal> {
        val root = jsonParser.parseToJsonElement(jsonStr).jsonObject
        val merchant = root["merchant"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "Receipt" }
        val amount = (root["totalAmount"]?.jsonPrimitive?.longOrNull ?: 0L).coerceAtLeast(0L)
        val rawCategory = root["category"]?.jsonPrimitive?.content.orEmpty()
        val category = V61Translations.normalizeExpenseCategory(rawCategory)
        val dateText = root["dateText"]?.jsonPrimitive?.content?.trim().orEmpty()
        val itemsSummary = root["itemsSummary"]?.jsonPrimitive?.content?.trim().orEmpty()
        val summary = root["summary"]?.jsonPrimitive?.content?.trim().orEmpty()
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

    private fun stripPartialDbActionsBlock(rawText: String): String {
        val openIdx = rawText.indexOf("<db_actions>")
        return if (openIdx >= 0) rawText.substring(0, openIdx).trim() else rawText.trim()
    }

    private fun redactKey(text: String): String =
        text.replace(Regex("AIza[0-9A-Za-z_\\-]{20,}"), "[REDACTED_KEY]")

    fun parseActionBlock(rawText: String, isLiveApi: Boolean = true): GeminiReply {
        val regex = Regex("<db_actions>\\s*(\\[.*?])\\s*</db_actions>", setOf(RegexOption.DOT_MATCHES_ALL))
        val match = regex.find(rawText)
        val cleanText = if (match != null) rawText.replace(match.value, "").trim() else rawText.trim()
        val proposals = mutableListOf<AiActionProposal>()
        if (match != null) {
            runCatching {
                val arr: JsonArray = jsonParser.parseToJsonElement(match.groupValues[1]).jsonArray
                arr.forEach { el ->
                    val o = el.jsonObject
                    val title = o["title"]?.jsonPrimitive?.content?.trim().orEmpty()
                    if (title.isNotEmpty()) {
                        proposals.add(
                            AiActionProposal(
                                type = o["type"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "ADD_WISH" },
                                day = o["day"]?.jsonPrimitive?.intOrNull?.coerceAtLeast(1) ?: com.example.domain.AiChange.dayWhenNotSaid(o["type"]?.jsonPrimitive?.content),
                                time = o["time"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { com.example.domain.AiChange.timeWhenNotSaid(o["type"]?.jsonPrimitive?.content) },
                                title = title,
                                note = o["note"]?.jsonPrimitive?.content?.trim().orEmpty(),
                                category = o["category"]?.jsonPrimitive?.content?.trim().orEmpty(),
                                amount = (o["amount"]?.jsonPrimitive?.longOrNull ?: 0L).coerceAtLeast(0L)
                            )
                        )
                    }
                }
            }
        }
        return GeminiReply(displayText = cleanText, proposals = proposals, isLiveApi = isLiveApi)
    }

    suspend fun generatePlanScript(
        snapshot: com.example.service.PlanScriptSnapshot,
        instruction: String,
        modelName: String = PRIMARY_MODEL,
        temperature: Float = 0.25f,
        language: AppLanguage = AppLanguage.JA
    ): Result<String> = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val apiKey = resolveGeminiApiKey()
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("GEMINI_API_KEY environment variable is not configured for Desktop AI script generation.")
            )
        }
        val prompt = com.example.service.PlanScriptEngine.buildExternalAiPromptTemplate(snapshot, instruction)
        try {
            val rawOut = runWithFailover(primaryModel = modelName) { model, thinkingLevel, timeoutMs ->
                val payload = buildJsonObject {
                    put("contents", buildJsonArray {
                        add(buildJsonObject {
                            put("role", "user")
                            put("parts", buildJsonArray { add(buildJsonObject { put("text", prompt) }) })
                        })
                    })
                    put("generationConfig", buildJsonObject {
                        put("temperature", temperature.toDouble().coerceIn(0.05, 0.9))
                        put("maxOutputTokens", 32768)
                        put("thinkingConfig", buildJsonObject { put("thinkingLevel", thinkingLevel) })
                    })
                }.toString()
                streamGeminiSse(apiKey, model, payload, timeoutMs.toInt()) {}
            }
            val extracted = com.example.service.PlanScriptEngine.extractPlanScriptJson(rawOut)
                ?: return@withContext Result.failure(IllegalStateException(strings.services.shioriEmptyErr))
            Result.success(extracted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(redactKey(e.message ?: strings.services.aiTimeoutErr)))
        }
    }

    fun generateBookletHtml(
        snapshot: ShioriTripSnapshot,
        stylePrompt: String,
        paperSize: ShioriPaperSize,
        inkSaver: Boolean,
        language: AppLanguage
    ): AiCodedShioriResult {
        val raw = ShioriPrintBookletEngine.generateHtml(
            snapshot = snapshot,
            options = ShioriPrintOptions(
                paperSize = paperSize,
                inkSaverMonochrome = inkSaver,
                customTagline = stylePrompt.take(80)
            ),
            language = language
        )
        val clean = ShioriHtmlSanitizer.sanitize(raw, snapshot.plan.title, language = language)
        val strings = AppLocalization.stringsFor(language)
        return AiCodedShioriResult(
            html = clean,
            summary = strings.services.shioriGeneratedOk,
            isLiveApi = false,
            errorMessage = null
        )
    }

    suspend fun refineBookletHtml(
        currentHtml: String,
        instruction: String,
        snapshot: ShioriTripSnapshot,
        language: AppLanguage,
        modelName: String = PRIMARY_MODEL
    ): AiCodedShioriResult = withContext(Dispatchers.IO) {
        val strings = AppLocalization.stringsFor(language)
        val cleanInst = instruction.trim()
        if (cleanInst.isBlank()) {
            return@withContext AiCodedShioriResult(
                html = currentHtml,
                summary = "",
                isLiveApi = false,
                errorMessage = strings.services.shioriEmptyErr
            )
        }
        val baseHtml = if (currentHtml.isBlank()) {
            generateBookletHtml(snapshot, cleanInst, ShioriPaperSize.A4_PORTRAIT, false, language).html
        } else {
            ShioriHtmlSanitizer.sanitize(currentHtml, snapshot.plan.title, language)
        }
        val apiKey = resolveGeminiApiKey()
        if (apiKey.isNotBlank()) {
            val eff = AppLanguage.resolveEffective(language)
            val prompt = buildString {
                appendLine("Update the existing self-contained HTML print booklet according to the user's instruction.")
                appendLine("Respond ONLY with complete valid HTML starting with <!doctype html> or <html>. Do NOT include markdown fences or <script> tags.")
                appendLine("Output visible copy in ${eff.nativeLabel}.")
                appendLine("Instruction: ${cleanInst.take(600)}")
                appendLine("Trip: ${snapshot.plan.title} (${snapshot.plan.destinations}, ${snapshot.plan.days})")
                appendLine("Current HTML:")
                appendLine(baseHtml.take(200_000))
            }
            val liveResult = runCatching {
                val rawOut = runWithFailover(primaryModel = modelName) { model, thinkingLevel, timeoutMs ->
                    val payload = buildJsonObject {
                        put("contents", buildJsonArray {
                            add(buildJsonObject {
                                put("role", "user")
                                put("parts", buildJsonArray { add(buildJsonObject { put("text", prompt) }) })
                            })
                        })
                        put("generationConfig", buildJsonObject {
                            put("temperature", 0.5)
                            put("maxOutputTokens", 32768)
                            put("thinkingConfig", buildJsonObject { put("thinkingLevel", thinkingLevel) })
                        })
                    }.toString()
                    streamGeminiSse(apiKey, model, payload, timeoutMs.toInt()) {}
                }
                val stripped = rawOut.trim()
                    .removePrefix("```html")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
                val sanitized = ShioriHtmlSanitizer.sanitize(stripped, snapshot.plan.title, language)
                if (sanitized.length < 120) error("Empty HTML response")
                AiCodedShioriResult(
                    html = sanitized,
                    summary = "${strings.services.shioriGeneratedOk} ($cleanInst)",
                    isLiveApi = true,
                    errorMessage = null
                )
            }.getOrNull()
            if (liveResult != null) return@withContext liveResult
        }

        val lower = cleanInst.lowercase()
        val extraCss = buildString {
            appendLine("<style data-refined=\"true\">")
            if ("dark" in lower || "黒" in lower || "ダーク" in lower) {
                appendLine("body, .page, .card, .sheet { background: #141824 !important; color: #f1f5f9 !important; border-color: #334155 !important; }")
            } else if ("mono" in lower || "モノクロ" in lower || "白黒" in lower) {
                appendLine("html { filter: grayscale(100%) contrast(1.08); }")
            }
            if ("compact" in lower || "省" in lower || "小さ" in lower) {
                appendLine("body { font-size: 11px !important; line-height: 1.38 !important; }")
            } else if ("large" in lower || "大き" in lower) {
                appendLine("body { font-size: 14px !important; line-height: 1.65 !important; }")
            }
            appendLine(".refined-note-banner { margin: 10px 0; padding: 8px 12px; border-left: 4px solid #6366f1; background: rgba(99,102,241,0.08); font-size: 12px; }")
            appendLine("</style>")
        }
        val escapedNote = cleanInst.take(140)
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val bannerHtml = "<div class=\"refined-note-banner\">$escapedNote</div>"
        val patched = buildString {
            var html = baseHtml
            val headMatch = Regex("</head>", RegexOption.IGNORE_CASE).find(html)
            html = if (headMatch != null) {
                html.replaceRange(headMatch.range, "$extraCss${headMatch.value}")
            } else {
                "$extraCss$html"
            }
            val bodyMatch = Regex("<body([^>]*)>", RegexOption.IGNORE_CASE).find(html)
            html = if (bodyMatch != null) {
                html.replaceRange(bodyMatch.range, "${bodyMatch.value}$bannerHtml")
            } else {
                "$bannerHtml$html"
            }
            append(ShioriHtmlSanitizer.sanitize(html, snapshot.plan.title, language))
        }
        AiCodedShioriResult(
            html = patched,
            summary = "${strings.services.shioriGeneratedOk} ($cleanInst)",
            isLiveApi = false,
            errorMessage = null
        )
    }
}
