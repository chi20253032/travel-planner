package com.example.service

import androidx.compose.runtime.Immutable
import com.example.core.i18n.AppLanguage
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class UpdateScreenLayout {
    GLASS_CARD,
    SEASONAL_HERO,
    MINIMAL_STRIP,
    EDITORIAL
}

enum class UpdateScreenMotif {
    WAVE,
    AURORA,
    SAKURA,
    SNOW,
    SUNSET
}

enum class UpdateProgressStyle {
    WAVE,
    SEGMENTED,
    LINEAR
}

@Immutable
@Serializable
data class UpdateScreenHighlight(
    val labelJa: String = "",
    val labelEn: String = "",
    val glyph: String = "sparkles"
) {
    fun localizedLabel(language: AppLanguage): String = when (AppLanguage.resolveEffective(language)) {
        AppLanguage.JA -> labelJa.ifBlank { labelEn }
        else -> labelEn.ifBlank { labelJa }
    }
}

/**
 * Strictly declarative Server-Driven UI (SDUI) theme specification for the Data Update screen.
 * Contains zero executable code — only validated colors, enums, and localized copy.
 */
@Immutable
@Serializable
data class UpdateScreenThemeConfig(
    val themeId: String = "default_glass",
    val layout: String = UpdateScreenLayout.GLASS_CARD.name,
    val accentHex: String = "",
    val gradientStartHex: String = "",
    val gradientEndHex: String = "",
    val motif: String = UpdateScreenMotif.WAVE.name,
    val progressStyle: String = UpdateProgressStyle.WAVE.name,
    val titleJa: String = "",
    val titleEn: String = "",
    val subtitleJa: String = "",
    val subtitleEn: String = "",
    val badgeLabel: String = "",
    val tipsJa: List<String> = emptyList(),
    val tipsEn: List<String> = emptyList(),
    val highlights: List<UpdateScreenHighlight> = emptyList()
) {
    fun resolveLayout(): UpdateScreenLayout =
        UpdateScreenLayout.entries.firstOrNull { it.name.equals(layout.trim(), ignoreCase = true) }
            ?: UpdateScreenLayout.GLASS_CARD

    fun resolveMotif(): UpdateScreenMotif =
        UpdateScreenMotif.entries.firstOrNull { it.name.equals(motif.trim(), ignoreCase = true) }
            ?: UpdateScreenMotif.WAVE

    fun resolveProgressStyle(): UpdateProgressStyle =
        UpdateProgressStyle.entries.firstOrNull { it.name.equals(progressStyle.trim(), ignoreCase = true) }
            ?: UpdateProgressStyle.WAVE

    fun validAccentHex(): String? = validateHexColorOrNull(accentHex)
    fun validGradientStartHex(): String? = validateHexColorOrNull(gradientStartHex)
    fun validGradientEndHex(): String? = validateHexColorOrNull(gradientEndHex)

    fun localizedTitle(language: AppLanguage, fallback: String): String {
        val candidate = when (AppLanguage.resolveEffective(language)) {
            AppLanguage.JA -> titleJa.ifBlank { titleEn }
            else -> titleEn.ifBlank { titleJa }
        }
        return candidate.take(64).ifBlank { fallback }
    }

    fun localizedSubtitle(language: AppLanguage, fallback: String): String {
        val candidate = when (AppLanguage.resolveEffective(language)) {
            AppLanguage.JA -> subtitleJa.ifBlank { subtitleEn }
            else -> subtitleEn.ifBlank { subtitleJa }
        }
        return candidate.take(140).ifBlank { fallback }
    }

    fun localizedTips(language: AppLanguage): List<String> {
        val raw = when (AppLanguage.resolveEffective(language)) {
            AppLanguage.JA -> tipsJa.ifEmpty { tipsEn }
            else -> tipsEn.ifEmpty { tipsJa }
        }
        return raw.map { it.trim().take(120) }.filter { it.isNotEmpty() }.take(6)
    }

    fun sanitizedHighlights(): List<UpdateScreenHighlight> =
        highlights
            .filter { it.labelJa.isNotBlank() || it.labelEn.isNotBlank() }
            .take(5)
            .map {
                it.copy(
                    labelJa = it.labelJa.trim().take(28),
                    labelEn = it.labelEn.trim().take(28),
                    glyph = it.glyph.trim().ifBlank { "sparkles" }.take(24)
                )
            }

    fun sanitized(): UpdateScreenThemeConfig = copy(
        themeId = themeId.trim().take(48).ifBlank { "default_glass" },
        layout = resolveLayout().name,
        accentHex = validAccentHex().orEmpty(),
        gradientStartHex = validGradientStartHex().orEmpty(),
        gradientEndHex = validGradientEndHex().orEmpty(),
        motif = resolveMotif().name,
        progressStyle = resolveProgressStyle().name,
        titleJa = titleJa.trim().take(64),
        titleEn = titleEn.trim().take(64),
        subtitleJa = subtitleJa.trim().take(140),
        subtitleEn = subtitleEn.trim().take(140),
        badgeLabel = badgeLabel.trim().take(24),
        tipsJa = tipsJa.map { it.trim().take(120) }.filter { it.isNotEmpty() }.take(6),
        tipsEn = tipsEn.map { it.trim().take(120) }.filter { it.isNotEmpty() }.take(6),
        highlights = sanitizedHighlights()
    )

    companion object {
        val DEFAULT = UpdateScreenThemeConfig()
        private val HEX_COLOR_REGEX = Regex("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")

        fun validateHexColorOrNull(raw: String): String? {
            val cleaned = raw.trim()
            return if (HEX_COLOR_REGEX.matches(cleaned)) cleaned.uppercase() else null
        }

        fun parseHexToArgbLong(hex: String?): Long? {
            val valid = hex?.let { validateHexColorOrNull(it) } ?: return null
            val body = valid.removePrefix("#")
            return if (body.length == 6) {
                0xFF000000L or body.toLong(16)
            } else {
                body.toLong(16)
            }
        }
    }
}

@Immutable
@Serializable
data class RemotePackDescriptor(
    val id: String = "",
    val revision: String = "",
    val path: String = "",
    val sizeBytes: Long = 0L,
    val sha256: String = ""
) {
    fun isSafeRelativePath(): Boolean {
        val trimmed = path.trim()
        return trimmed.isNotEmpty() &&
            !trimmed.startsWith("/") &&
            !trimmed.contains("..") &&
            !trimmed.contains("://") &&
            trimmed.endsWith(".json", ignoreCase = true)
    }

    fun isValidSha256(): Boolean =
        sha256.trim().length == 64 && sha256.trim().all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
}

@Immutable
@Serializable
data class RemoteTemplateBlueprint(
    val id: String = "",
    val title: String = "",
    val destinations: String = "",
    val days: String = "1泊2日",
    val transport: String = "",
    val accommodation: String = "",
    val memo: String = "",
    val badge: String = "",
    val checklist: List<String> = emptyList()
)

@Immutable
@Serializable
data class RemotePackingPreset(
    val id: String = "",
    val label: String = "",
    val items: List<String> = emptyList()
)

@Immutable
@Serializable
data class RemoteTemplatesPack(
    val revision: String = "",
    val blueprints: List<RemoteTemplateBlueprint> = emptyList(),
    val packingPresets: List<RemotePackingPreset> = emptyList()
)

@Immutable
@Serializable
data class RemoteSeasonalSpot(
    val id: String = "",
    val name: String = "",
    val area: String = "",
    val season: String = "all",
    val category: String = "",
    val note: String = "",
    val estimatedCost: Long = 0L
)

@Immutable
@Serializable
data class RemoteSeasonalSpotsPack(
    val revision: String = "",
    val spots: List<RemoteSeasonalSpot> = emptyList()
)

@Immutable
@Serializable
data class RemoteShioriPrompt(
    val id: String = "",
    val title: String = "",
    val badge: String = "",
    val prompt: String = ""
)

@Immutable
@Serializable
data class RemotePlanScriptTemplate(
    val id: String = "",
    val title: String = "",
    val badge: String = "",
    val scriptJson: String = ""
)

@Immutable
@Serializable
data class RemoteShioriAiPromptsPack(
    val revision: String = "",
    val shioriPrompts: List<RemoteShioriPrompt> = emptyList(),
    val planScripts: List<RemotePlanScriptTemplate> = emptyList()
)

@Immutable
@Serializable
data class RemoteNoticeItem(
    val id: String = "",
    val titleJa: String = "",
    val titleEn: String = "",
    val bodyJa: String = "",
    val bodyEn: String = "",
    val level: String = "info",
    val dateIso: String = ""
) {
    fun localizedTitle(language: AppLanguage): String = when (AppLanguage.resolveEffective(language)) {
        AppLanguage.JA -> titleJa.ifBlank { titleEn }
        else -> titleEn.ifBlank { titleJa }
    }

    fun localizedBody(language: AppLanguage): String = when (AppLanguage.resolveEffective(language)) {
        AppLanguage.JA -> bodyJa.ifBlank { bodyEn }
        else -> bodyEn.ifBlank { bodyJa }
    }
}

@Immutable
@Serializable
data class RemoteNoticesPack(
    val revision: String = "",
    val notices: List<RemoteNoticeItem> = emptyList()
)

@Immutable
@Serializable
data class RemotePackStatus(
    val id: String = "",
    val revision: String = "",
    val sizeBytes: Long = 0L,
    val verifiedSha256: Boolean = false,
    val sha256: String = ""
)

@Immutable
@Serializable
data class RemoteContentBundle(
    val packRevisions: Map<String, String> = emptyMap(),
    val packStatuses: Map<String, RemotePackStatus> = emptyMap(),
    val templates: RemoteTemplatesPack = RemoteTemplatesPack(),
    val seasonalSpots: RemoteSeasonalSpotsPack = RemoteSeasonalSpotsPack(),
    val shioriAiPrompts: RemoteShioriAiPromptsPack = RemoteShioriAiPromptsPack(),
    val notices: RemoteNoticesPack = RemoteNoticesPack(),
    /** How many entries the last update brought, by pack. */
    val lastChanges: Map<String, Int> = emptyMap()
) {
    /** The spots of [month] first, then those for any time, then the rest of the year in order. */
    fun spotsFor(month: Int): List<RemoteSeasonalSpot> {
        val year = listOf("winter", "spring", "summer", "autumn")
        val now = (month % 12) / 3
        return seasonalSpots.spots.sortedBy { spot ->
            val at = year.indexOf(spot.season.lowercase())
            when {
                at == now -> 0
                at < 0 -> 1
                else -> 2 + (at - now).mod(4)
            }
        }
    }

    fun hasAnyContent(): Boolean =
        templates.blueprints.isNotEmpty() ||
            templates.packingPresets.isNotEmpty() ||
            seasonalSpots.spots.isNotEmpty() ||
            shioriAiPrompts.shioriPrompts.isNotEmpty() ||
            shioriAiPrompts.planScripts.isNotEmpty() ||
            notices.notices.isNotEmpty()
}

object DataUpdateCodec {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun decodeTheme(rawJson: String): UpdateScreenThemeConfig {
        if (rawJson.isBlank()) return UpdateScreenThemeConfig.DEFAULT
        return runCatching {
            json.decodeFromString<UpdateScreenThemeConfig>(rawJson).sanitized()
        }.getOrDefault(UpdateScreenThemeConfig.DEFAULT)
    }

    fun encodeTheme(theme: UpdateScreenThemeConfig): String =
        runCatching { json.encodeToString(theme.sanitized()) }.getOrDefault("")

    fun decodeBundle(rawJson: String): RemoteContentBundle {
        if (rawJson.isBlank()) return RemoteContentBundle()
        return runCatching {
            json.decodeFromString<RemoteContentBundle>(rawJson)
        }.getOrDefault(RemoteContentBundle())
    }

    fun encodeBundle(bundle: RemoteContentBundle): String =
        runCatching { json.encodeToString(bundle) }.getOrDefault("")
}

object RemotePackIds {
    const val TEMPLATES = "templates"
    const val SEASONAL_SPOTS = "seasonal_spots"
    const val SHIORI_AI_PROMPTS = "shiori_ai_prompts"
    const val NOTICES = "notices"
    val ALL = listOf(TEMPLATES, SEASONAL_SPOTS, SHIORI_AI_PROMPTS, NOTICES)
}
