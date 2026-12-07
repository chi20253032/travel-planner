package com.example.desktop

import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.platform.fmt
import com.example.core.platform.platformHttpGetText
import com.example.data.models.AiAgentMemory
import com.example.data.models.TravelPlan
import com.example.service.AiActionProposal
import com.example.service.AiCodedShioriResult
import com.example.service.GeminiReply
import com.example.service.GitHubReleaseInfo
import com.example.service.shiori.ShioriHtmlSanitizer
import com.example.service.shiori.ShioriPaperSize
import com.example.service.shiori.ShioriPrintBookletEngine
import com.example.service.shiori.ShioriPrintOptions
import com.example.service.shiori.ShioriTripSnapshot
import com.example.shared.AppBuildInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import java.net.HttpURLConnection
import java.net.URL

object DesktopAiAndUpdateService {

    private val jsonParser = Json { ignoreUnknownKeys = true }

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

    suspend fun chatWithConcierge(
        prompt: String,
        activePlan: TravelPlan?,
        persona: String,
        temperature: Float,
        memories: List<AiAgentMemory>,
        language: AppLanguage
    ): GeminiReply {
        val apiKey = System.getenv("GEMINI_API_KEY")?.trim().orEmpty()
        if (apiKey.isNotEmpty()) {
            val remote = callGeminiRest(apiKey, prompt, activePlan, persona, temperature, memories, language)
            if (remote != null) return remote
        }
        return buildLocalContextualReply(prompt, activePlan, language)
    }

    private suspend fun callGeminiRest(
        apiKey: String,
        prompt: String,
        activePlan: TravelPlan?,
        persona: String,
        temperature: Float,
        memories: List<AiAgentMemory>,
        language: AppLanguage
    ): GeminiReply? = withContext(Dispatchers.IO) {
        runCatching {
            val eff = AppLanguage.resolveEffective(language)
            val systemText = buildString {
                appendLine("You are Tabi-Navi ($persona), a warm family travel planner AI.")
                appendLine("Respond concisely in ${eff.nativeLabel}.")
                if (activePlan != null) {
                    appendLine("Active Trip: ${activePlan.title} -> ${activePlan.destinations} (${activePlan.days})")
                }
                if (memories.isNotEmpty()) {
                    appendLine("Family notes: ${memories.joinToString { "${it.memoryKey}:${it.memoryValue}" }}")
                }
                appendLine("Optionally append <db_actions>[{\"type\":\"ADD_TIMELINE\",\"day\":1,\"time\":\"10:30\",\"title\":\"Spot\",\"note\":\"Details\"}]</db_actions>")
            }
            val payload = buildJsonObject {
                put("systemInstruction", buildJsonObject {
                    put("parts", buildJsonArray { add(buildJsonObject { put("text", systemText) }) })
                })
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "user")
                        put("parts", buildJsonArray { add(buildJsonObject { put("text", prompt) }) })
                    })
                })
                put("generationConfig", buildJsonObject {
                    put("temperature", temperature.toDouble().coerceIn(0.1, 1.3))
                })
            }.toString()

            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 35_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }
            conn.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(payload) }
            if (conn.responseCode !in 200..299) return@runCatching null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = jsonParser.parseToJsonElement(body).jsonObject
            val rawText = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("content")?.jsonObject?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("text")?.jsonPrimitive?.content.orEmpty()
            if (rawText.isBlank()) return@runCatching null
            parseActionBlock(rawText, isLiveApi = true)
        }.onFailure { err ->
            AppDiagnosticsLog.warn(DiagnosticCategory.AI, "Desktop Gemini REST fallback triggered: ${err.message}")
        }.getOrNull()
    }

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
                                day = (o["day"]?.jsonPrimitive?.intOrNull ?: 1).coerceAtLeast(1),
                                time = o["time"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "12:00" },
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

    private fun buildLocalContextualReply(
        prompt: String,
        plan: TravelPlan?,
        language: AppLanguage
    ): GeminiReply {
        val strings = AppLocalization.stringsFor(language)
        val dest = plan?.destinations?.ifBlank { strings.services.defaultPlanDest } ?: strings.services.defaultPlanDest
        val eff = AppLanguage.resolveEffective(language)
        val isRain = prompt.contains("雨", true) || prompt.contains("rain", true) || prompt.contains("indoor", true)
        val isPacking = prompt.contains("持ち物", true) || prompt.contains("pack", true) || prompt.contains("準備", true)

        val text = when {
            isRain -> when (eff) {
                AppLanguage.JA -> "$dest 向けの雨天プランを提案します。屋内の水族館・科学館・駅直結グルメを軸に、移動距離を短くする行程が安全です。"
                else -> "Here is a rainy-day indoor plan for $dest focusing on covered attractions, short transfers, and family rest stops."
            }
            isPacking -> when (eff) {
                AppLanguage.JA -> "$dest 旅行の持ち物チェック候補をまとめました。救急ポーチ・雨具・モバイルバッテリーを優先追加できます。"
                else -> "Here are recommended family packing essentials for $dest including first-aid items, rain gear, and power bank."
            }
            else -> when (eff) {
                AppLanguage.JA -> "「${plan?.title ?: strings.appTitle}」($dest) に合わせて、無理のない移動ペースと休憩ポイント入りの候補を作成しました。"
                else -> "Prepared a family-paced itinerary suggestion for ${plan?.title ?: strings.appTitle} ($dest) with kid-friendly rest stops."
            }
        }

        val proposals = when {
            isRain -> listOf(
                AiActionProposal(type = "ADD_TIMELINE", day = 1, time = "13:30", title = "$dest Indoor Science & Aquarium", note = "Stroller-friendly backup"),
                AiActionProposal(type = "ADD_CHECKLIST", title = "Foldable rain poncho & towel")
            )
            isPacking -> listOf(
                AiActionProposal(type = "ADD_CHECKLIST", title = "Family First-Aid & Thermometer"),
                AiActionProposal(type = "ADD_CHECKLIST", title = "20,000mAh USB-C Power Bank")
            )
            else -> listOf(
                AiActionProposal(type = "ADD_TIMELINE", day = 1, time = "15:00", title = "$dest Scenic Lounge & Tea Break", note = "45 min rest buffer"),
                AiActionProposal(type = "ADD_WISH", category = "観光", title = "$dest Family Observatory", note = "Suggested from desktop planner")
            )
        }
        return GeminiReply(displayText = text, proposals = proposals, isLiveApi = false)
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
        val clean = ShioriHtmlSanitizer.sanitize(raw, language = language)
        val strings = AppLocalization.stringsFor(language)
        return AiCodedShioriResult(
            html = clean,
            summary = strings.services.shioriGeneratedOk,
            isLiveApi = false,
            errorMessage = null
        )
    }
}
