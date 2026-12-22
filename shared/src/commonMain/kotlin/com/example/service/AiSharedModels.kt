package com.example.service

import kotlinx.serialization.Serializable

@Serializable
data class AiActionProposal(
    val type: String, // ADD_TIMELINE, ADD_CHECKLIST, ADD_FOOD, ADD_WISH, SAVE_MEMORY, ADD_EXPENSE
    val day: Int = 1,
    val time: String = "12:00",
    val title: String = "",
    val note: String = "",
    val category: String = "",
    val amount: Long = 0L
)

@Serializable
data class AiHistoryTurn(
    val isUser: Boolean,
    val text: String
)

@Serializable
data class GeminiReply(
    val displayText: String,
    val proposals: List<AiActionProposal> = emptyList(),
    val isLiveApi: Boolean = true,
    val errorMessage: String? = null
)

@Serializable
data class GeminiModelOption(
    val id: String,
    val label: String,
    val badge: String
)

@Serializable
data class AiShioriStylePreset(
    val id: String,
    val label: String,
    val badge: String,
    val prompt: String
)

@Serializable
data class AiCodedShioriResult(
    val html: String,
    val summary: String,
    val isLiveApi: Boolean,
    val errorMessage: String? = null
) {
    val isSuccess: Boolean get() = errorMessage == null && html.isNotBlank()
}

object AiPresetsCatalog {
    const val HELIUM_MODEL = "gemini-helium"
    const val HYDROGEN_MODEL = "gemini-4-hydrogen"
    const val DEFAULT_MODEL = HELIUM_MODEL
    const val MODEL_DISPLAY_NAME = "Gemini Helium"
    const val HYDROGEN_DISPLAY_NAME = "Gemini 4 Hydrogen"

    val RECOMMENDED_MODELS: List<GeminiModelOption> = listOf(
        GeminiModelOption(HELIUM_MODEL, MODEL_DISPLAY_NAME, "Default"),
        GeminiModelOption(HYDROGEN_MODEL, HYDROGEN_DISPLAY_NAME, "Classic")
    )

    fun normalizeModelName(requested: String? = null): String = when (requested?.trim()) {
        HYDROGEN_MODEL -> HYDROGEN_MODEL
        HELIUM_MODEL -> HELIUM_MODEL
        else -> DEFAULT_MODEL
    }

    fun displayNameFor(modelId: String?): String = when (normalizeModelName(modelId)) {
        HYDROGEN_MODEL -> HYDROGEN_DISPLAY_NAME
        else -> MODEL_DISPLAY_NAME
    }

    fun alternateModelFor(modelId: String?): String = when (normalizeModelName(modelId)) {
        HYDROGEN_MODEL -> HELIUM_MODEL
        else -> HYDROGEN_MODEL
    }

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
}
