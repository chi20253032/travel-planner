package com.example.service

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.core.foundation.AppDiagnosticsLog
import com.example.core.foundation.DiagnosticCategory
import com.example.data.models.AiAgentMemory
import com.example.service.shiori.ShioriHtmlSanitizer
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray

data class AiActionProposal(
    val type: String, // ADD_TIMELINE, ADD_CHECKLIST, ADD_FOOD, ADD_WISH, SAVE_MEMORY
    val day: Int = 1,
    val time: String = "12:00",
    val title: String = "",
    val note: String = "",
    val category: String = ""
)

data class GeminiReply(
    val displayText: String,
    val proposals: List<AiActionProposal> = emptyList(),
    val isLiveApi: Boolean = true
)

data class GeminiModelOption(
    val id: String,
    val label: String,
    val badge: String
)

data class AiShioriStylePreset(
    val id: String,
    val label: String,
    val badge: String,
    val prompt: String
)

data class AiCodedShioriResult(
    val html: String,
    val summary: String,
    val isLiveApi: Boolean,
    val errorMessage: String? = null
) {
    val isSuccess: Boolean get() = errorMessage == null && html.isNotBlank()
}

/**
 * Cloud Gemini service backed by Firebase AI Logic (`Firebase.ai`) and App Check.
 * Requires zero manual API keys and supports streaming chat, multimodal vision,
 * and AI-coded HTML5/CSS3/SVG shiori booklet generation.
 */
object GeminiService {

    private const val TAG = "GeminiService"
    private const val AI_TIMEOUT_MS = 60_000L
    private const val MAX_INLINE_IMAGE_BYTES = 18 * 1024 * 1024 // keep strictly under 20MB limit
    private const val MAX_DECODED_IMAGE_DIM = 1600

    const val DEFAULT_MODEL = "gemini-4-hydrogen"
    const val MODEL_DISPLAY_NAME = "Gemini 4 Hydrogen"

    val RECOMMENDED_MODELS: List<GeminiModelOption> = listOf(
        GeminiModelOption(DEFAULT_MODEL, MODEL_DISPLAY_NAME, "固定・最上位推論＆マルチモーダル")
    )

    val AI_SHIORI_STYLE_PRESETS: List<AiShioriStylePreset> = listOf(
        AiShioriStylePreset(
            id = "editorial_magazine",
            label = "雑誌エディトリアル",
            badge = "誌面風",
            prompt = "旅雑誌の特集号のような洗練された2カラム組版。大きな号数バッジ、インラインSVGの幾何学表紙グラフィック、日程ごとのタイムライン線、予算バーグラフ、グルメ特集枠をHTML/CSS/SVGで美しく構成してください。"
        ),
        AiShioriStylePreset(
            id = "craft_ticket_note",
            label = "旅ノート＆きっぷ",
            badge = "手帖風",
            prompt = "クラフト紙と切符のミシン目デザイン。SVGのスタンプ枠や列車チケット風ヘッダー、手書き風の余白メモ欄、点線区切り、持ち物チェックボックスを印刷映えするように設計してください。"
        ),
        AiShioriStylePreset(
            id = "wa_modern_onsen",
            label = "和モダン温泉案内",
            badge = "和風冊子",
            prompt = "日本の高級旅館パンフレットのような和モダン装丁。青海波や市松模様をインラインSVGで控えめに添え、朱色と墨色と生成り紙の配色、縦帯の見出し、温泉と食事処の案内枠を上品に組んでください。"
        ),
        AiShioriStylePreset(
            id = "kids_adventure_map",
            label = "子ども探検ガイド",
            badge = "親子向け",
            prompt = "子どもが印刷して持ち歩きたくなる探検ブック風。SVGのコンパスや星マーク、丸みのある大きなカード、ミッション型ビンゴ表、迷子対策の緊急連絡カードを見やすく配置してください。"
        ),
        AiShioriStylePreset(
            id = "nordic_minimal_mono",
            label = "北欧ミニマル省インク",
            badge = "白黒最適",
            prompt = "白黒レーザープリンタでも極めて美しい北欧ミニマルデザイン。塗りつぶしを抑え、細い罫線・余白・タイポグラフィの強弱・線画SVGイラストだけで高品位なA4しおりを構成してください。"
        ),
        AiShioriStylePreset(
            id = "retro_railway_timetable",
            label = "レトロ鉄道時刻表",
            badge = "鉄旅風",
            prompt = "昭和〜平成の鉄道時刻表＆旅ガイド冊子風。駅名標モチーフのSVGヘッダー、発着時刻が際立つ等幅風の時刻表グリッド、乗り換えメモ枠、駅弁＆名物リストを緻密にレイアウトしてください。"
        )
    )

    /**
     * Firebase AI Logic relies on App Check attestation rather than a manual client API key.
     * Kept for UI & Web SPA status compatibility.
     */
    fun hasValidApiKey(): Boolean = true

    fun normalizeModelName(@Suppress("UNUSED_PARAMETER") requested: String? = null): String = DEFAULT_MODEL

    fun redactSecrets(text: String): String {
        var sanitized = text.replace(Regex("(?i)([?&]key=)[^&\\s\"']+"), "$1[REDACTED]")
        sanitized = sanitized.replace(Regex("AIza[0-9A-Za-z_\\-]{20,}"), "[REDACTED_KEY]")
        sanitized = sanitized.replace(Regex("(?i)(Bearer\\s+)[A-Za-z0-9._~+/=-]+"), "$1[REDACTED_TOKEN]")
        return sanitized
    }

    suspend fun fetchAvailableModels(): Result<List<String>> = Result.success(
        RECOMMENDED_MODELS.map { it.id }
    )

    private fun buildGenerativeModel(
        modelName: String,
        systemInstructionText: String,
        temperature: Float,
        maxOutputTokens: Int? = null
    ): GenerativeModel {
        val safeModel = normalizeModelName(modelName)
        val config = generationConfig {
            this.temperature = temperature.coerceIn(0.1f, 1.3f)
            if (maxOutputTokens != null) {
                this.maxOutputTokens = maxOutputTokens
            }
        }
        return Firebase.ai.generativeModel(
            modelName = safeModel,
            generationConfig = config,
            systemInstruction = content { text(systemInstructionText) }
        )
    }

    private fun buildTravelAgentSystemInstruction(
        persona: String,
        planContext: String,
        memories: List<AiAgentMemory>
    ): String {
        val memoryText = if (memories.isEmpty()) {
            "まだ保存された家族メモリはありません。"
        } else {
            memories.joinToString("\n") { "- [${it.category}] ${it.memoryKey}: ${it.memoryValue}" }
        }

        return """
            あなたは日本の家族旅行専門AIコンシェルジュ「旅ナビ」です。
            ペルソナ: $persona
            現在の旅行コンテキスト:
            $planContext

            家族の長期メモリ:
            $memoryText

            回答は親しみやすく簡潔な日本語で行い、安全・子連れ配慮・現実的な移動時間を重視してください。
            もしユーザーの発言から「予定追加」「持ち物追加」「食事追加」「行きたい場所追加」「家族の好み記憶」を提案できる場合は、
            回答の末尾に必ず以下のJSONブロックを1つだけ含めてください（該当がない場合は含めなくてよい）：
            <db_actions>
            [
              {"type":"ADD_TIMELINE","day":1,"time":"10:30","title":"スポット名","note":"補足"},
              {"type":"ADD_CHECKLIST","title":"持ち物名"},
              {"type":"ADD_FOOD","day":1,"category":"昼食","title":"お店名","note":"補足"},
              {"type":"ADD_WISH","category":"観光","title":"場所名","note":"補足"},
              {"type":"SAVE_MEMORY","category":"FAMILY_PREFERENCE","title":"記憶キー","note":"内容"}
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
     * Streams Gemini responses token-by-token via Firebase AI Logic to minimize time-to-first-token.
     */
    suspend fun chatWithTravelAgentStream(
        userMessage: String,
        modelName: String,
        persona: String,
        temperature: Float,
        planContext: String,
        memories: List<AiAgentMemory>,
        imageBase64: String? = null,
        onPartialText: (String) -> Unit = {}
    ): GeminiReply = withContext(Dispatchers.IO) {
        val systemInstruction = buildTravelAgentSystemInstruction(persona, planContext, memories)
        val bitmap = decodeBoundedBitmap(imageBase64)
        val inputContent = content {
            text(userMessage)
            if (bitmap != null) {
                image(bitmap)
            }
        }
        val accumulated = StringBuilder()

        try {
            val model = buildGenerativeModel(
                modelName = modelName,
                systemInstructionText = systemInstruction,
                temperature = temperature
            )
            withTimeout(AI_TIMEOUT_MS) {
                model.generateContentStream(inputContent).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        val visibleText = stripPartialDbActionsBlock(accumulated.toString())
                        if (visibleText.isNotBlank()) {
                            onPartialText(visibleText)
                        }
                    }
                }
            }
            val fullText = accumulated.toString().ifBlank { "応答を取得できませんでした。" }
            parseGeminiReply(fullText)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming chat timed out", e)
            AppDiagnosticsLog.warn(DiagnosticCategory.AI, "AI chat timed out after ${AI_TIMEOUT_MS / 1000}s")
            GeminiReply(
                displayText = "クラウドAIからの応答が60秒でタイムアウトしました。通信環境を確認してもう一度お試しください。",
                proposals = emptyList(),
                isLiveApi = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI Logic chat failed", e)
            val safeMsg = redactSecrets(e.localizedMessage ?: "Unknown error")
            AppDiagnosticsLog.error(DiagnosticCategory.AI, "AI chat failed: $safeMsg")
            GeminiReply(
                displayText = "クラウドAI接続に失敗しました（オフラインまたはApp Check/APIエラー）:\n$safeMsg",
                proposals = emptyList(),
                isLiveApi = false
            )
        } finally {
            runCatching { bitmap?.recycle() }
        }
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
        imageBase64: String? = null
    ): GeminiReply = chatWithTravelAgentStream(
        userMessage = userMessage,
        modelName = modelName,
        persona = persona,
        temperature = temperature,
        planContext = planContext,
        memories = memories,
        imageBase64 = imageBase64
    )

    /**
     * AI writes complete, print-ready HTML5 + CSS3 (@page / @media print) + inline SVG code
     * directly (NOT image generation) for a customized travel shiori booklet.
     */
    suspend fun generateCodedShioriHtml(
        tripContext: String,
        stylePrompt: String,
        paperSizeLabel: String = "A4 portrait",
        inkSaver: Boolean = false,
        modelName: String = DEFAULT_MODEL,
        temperature: Float = 0.65f
    ): AiCodedShioriResult = withContext(Dispatchers.IO) {
        val systemInstruction = """
            あなたは日本の印刷デザイナー兼フロントエンド設計者です。画像生成は使わず、すべて純粋な HTML5 + 埋め込み <style> CSS3 + インライン <svg> コードだけで、そのまま印刷・PDF保存できる最高品質の「旅のしおり」を1ファイルでコーディングしてください。

            【絶対厳守ルール】
            1. 出力は <!DOCTYPE html><html lang="ja">...</html> の完全なHTMLコードのみ（余計な前置きや解説は不要）。
            2. <script> タグ、インラインイベント属性 (onclick等)、<iframe>、外部URL (http/https画像や外部WebフォントやCDN) は一切禁止。完全オフライン自己完結コードにすること。
            3. 生のUnicode絵文字は使わず、表紙アート・区切り装飾・アイコン・予算グラフはすべて美しいインライン <svg viewBox="..."> で描くこと。
            4. 必ず @page { size: $paperSizeLabel; margin: 11mm; } と @media print { * { -webkit-print-color-adjust: exact; print-color-adjust: exact; } } と break-inside: avoid を記述し、印刷崩れを防ぐこと。
            5. 省インクモード: ${if (inkSaver) "ON（背景の濃いベタ塗りを避け、白ベース＋細い罫線＋線画SVGのモノクロ印刷最適設計にする）" else "OFF（テーマカラーとグラデーション・SVGイラストを活かした美しい冊子デザインにする）"}
            6. 提供された実データ（旅程・持ち物・食事・予算・メンバー・集合スポット・メモ・ビンゴ等）を漏れなく丁寧に組み込むこと。存在しない架空データで上書きしないこと。
        """.trimIndent()

        val userPrompt = """
            以下の旅行データとデザイン要望に基づいて、印刷＆閲覧に最適な HTML/CSS/SVG の旅のしおりコードを書いてください。

            【デザイン要望】
            ${stylePrompt.ifBlank { "洗練された日本の旅行雑誌風レイアウト。表紙SVGイラスト、日程タイムライン、予算グラフ、持ち物チェックリスト、安全連絡欄をバランス良く配置。" }}

            【旅行データ】
            $tripContext
        """.trimIndent()

        callGeminiForHtmlCode(
            systemInstruction = systemInstruction,
            userPrompt = userPrompt,
            modelName = modelName,
            temperature = temperature,
            successSummary = "AIがHTML/CSS/SVGコードでオリジナルしおりを設計しました。"
        )
    }

    /**
     * Iteratively refines an existing HTML/CSS/SVG shiori booklet according to user instructions.
     */
    suspend fun refineCodedShioriHtml(
        currentHtml: String,
        refinementPrompt: String,
        tripContext: String,
        modelName: String = DEFAULT_MODEL,
        temperature: Float = 0.5f
    ): AiCodedShioriResult = withContext(Dispatchers.IO) {
        val trimmedCurrent = currentHtml.take(26000)

        val systemInstruction = """
            あなたは日本の印刷デザイナー兼HTML/CSS/SVGエンジニアです。
            既存の旅のしおりHTMLコードを、ユーザーの修正指示に従ってアップグレード・リファインしてください。

            【絶対厳守ルール】
            1. 出力は修正後の完全な <!DOCTYPE html><html lang="ja">...</html> コードのみ。
            2. <script>、イベントハンドラ属性、<iframe>、外部URL参照、生のUnicode絵文字は一切禁止。
            3. @page と @media print、break-inside: avoid を維持し、印刷品質をさらに高めること。
            4. 既存の旅行データは維持しつつ、指示されたデザイン・レイアウト・SVG図解・色調・余白・構成を確実に改善すること。
        """.trimIndent()

        val userPrompt = """
            【修正指示】
            $refinementPrompt

            【参照用旅行データ】
            ${tripContext.take(4000)}

            【現在のHTML/CSS/SVGコード】
            $trimmedCurrent
        """.trimIndent()

        callGeminiForHtmlCode(
            systemInstruction = systemInstruction,
            userPrompt = userPrompt,
            modelName = modelName,
            temperature = temperature,
            successSummary = "AIがしおりのHTML/CSS/SVGコードをリファインしました。"
        )
    }

    private suspend fun callGeminiForHtmlCode(
        systemInstruction: String,
        userPrompt: String,
        modelName: String,
        temperature: Float,
        successSummary: String
    ): AiCodedShioriResult {
        return try {
            val model = buildGenerativeModel(
                modelName = modelName,
                systemInstructionText = systemInstruction,
                temperature = temperature.coerceIn(0.1f, 1.2f),
                maxOutputTokens = 8192
            )
            val response = withTimeout(AI_TIMEOUT_MS) {
                model.generateContent(userPrompt)
            }
            val fullText = response.text.orEmpty()
            if (fullText.isBlank()) {
                return AiCodedShioriResult(
                    html = "",
                    summary = "",
                    isLiveApi = false,
                    errorMessage = "AIからHTMLコードが返されませんでした。もう一度お試しください。"
                )
            }
            val sanitizedHtml = ShioriHtmlSanitizer.sanitize(fullText)
            AiCodedShioriResult(
                html = sanitizedHtml,
                summary = successSummary,
                isLiveApi = true,
                errorMessage = null
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI coded shiori generation timed out", e)
            AppDiagnosticsLog.warn(DiagnosticCategory.SHIORI, "AI coded shiori timed out after ${AI_TIMEOUT_MS / 1000}s")
            AiCodedShioriResult(
                html = "",
                summary = "",
                isLiveApi = false,
                errorMessage = "AIしおりコード生成が60秒でタイムアウトしました。通信環境を確認して再実行してください。"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI coded shiori generation failed", e)
            val safeMsg = redactSecrets(e.localizedMessage ?: "Unknown error")
            AppDiagnosticsLog.error(DiagnosticCategory.SHIORI, "AI coded shiori failed: $safeMsg")
            AiCodedShioriResult(
                html = "",
                summary = "",
                isLiveApi = false,
                errorMessage = "AIしおりコード生成に失敗しました: $safeMsg"
            )
        }
    }

    private fun stripPartialDbActionsBlock(rawText: String): String {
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
                val arr = JSONArray(match.groupValues[1])
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    proposals.add(
                        AiActionProposal(
                            type = obj.optString("type", "ADD_WISH"),
                            day = obj.optInt("day", 1),
                            time = obj.optString("time", "12:00"),
                            title = obj.optString("title", ""),
                            note = obj.optString("note", ""),
                            category = obj.optString("category", "")
                        )
                    )
                }
            }
        }
        return GeminiReply(displayText = cleanText, proposals = proposals.filter { it.title.isNotBlank() }, isLiveApi = true)
    }
}
