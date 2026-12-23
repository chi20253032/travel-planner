package com.example.domain

import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.ExpressiveThemeId

/** Travel color applied to the whole phone ([accentHex]) and to the app ([themeId]). */
enum class TripColor(val code: String, val labelJa: String, val accentHex: String?, val themeId: ExpressiveThemeId?) {
    SEA("SEA", "海", "0EA5E9", ExpressiveThemeId.SUNSET_RESORT),
    SAKURA("SAKURA", "桜", "EC4899", ExpressiveThemeId.SAKURA_INDIGO),
    FOREST("FOREST", "森", "22C55E", ExpressiveThemeId.FOREST_PICNIC),
    ONSEN("ONSEN", "温泉", "D97706", ExpressiveThemeId.TAISHO_ROMAN),
    MATCHA("MATCHA", "抹茶", "5B8C3A", ExpressiveThemeId.KYOTO_MATCHA),
    STARS("STARS", "星空", "6366F1", ExpressiveThemeId.COSMIC_SPACE),
    KEEP("KEEP", "変えない", null, null);

    companion object {
        fun fromCode(raw: String): TripColor = entries.firstOrNull { it.code == raw } ?: SEA
    }
}

enum class TripTextSize(val code: String, val labelJa: String, val phoneScale: Float?, val appScale: Float) {
    LARGE("LARGE", "大きめ", 1.15f, 1.08f),
    EXTRA_LARGE("EXTRA_LARGE", "特大", 1.3f, 1.2f),
    KEEP("KEEP", "変えない", null, 1f);

    companion object {
        fun fromCode(raw: String): TripTextSize = entries.firstOrNull { it.code == raw } ?: LARGE
    }
}

enum class TripBrightnessTheme(val code: String, val labelJa: String) {
    BY_PRESET("BY_PRESET", "モードに合わせる"),
    LIGHT("LIGHT", "ライト"),
    DARK("DARK", "ダーク"),
    KEEP("KEEP", "変えない");

    companion object {
        fun fromCode(raw: String): TripBrightnessTheme = entries.firstOrNull { it.code == raw } ?: BY_PRESET
    }
}

/** How the phone and the app look while trip mode is on. */
data class TripLook(
    val color: TripColor = TripColor.SEA,
    val textSize: TripTextSize = TripTextSize.LARGE,
    val theme: TripBrightnessTheme = TripBrightnessTheme.BY_PRESET
) {
    /** True for dark, false for light, null to leave the user's own choice alone. */
    fun isDark(preset: TripModePreset): Boolean? = when (theme) {
        TripBrightnessTheme.LIGHT -> false
        TripBrightnessTheme.DARK -> true
        TripBrightnessTheme.KEEP -> null
        TripBrightnessTheme.BY_PRESET -> when (preset) {
            TripModePreset.OUTDOOR_ACTIVE -> false
            TripModePreset.BATTERY_SAVER, TripModePreset.NIGHT_REST -> true
            else -> null
        }
    }

    /** Identifies what the phone should currently show, to notice when it is out of date. */
    fun signature(preset: TripModePreset): String = "${preset.code}|${color.code}|${textSize.code}|${theme.code}"
}

val AppPreferencesState.tripLook: TripLook
    get() = TripLook(
        TripColor.fromCode(tripColorCode),
        TripTextSize.fromCode(tripTextSizeCode),
        TripBrightnessTheme.fromCode(tripThemeCode)
    )

/** The app's own look while trip mode is on. The user's saved theme is never modified. */
fun AppPreferencesState.withTripAppUi(): AppPreferencesState {
    if (!tripModeEnabled || !tripAppTheme) return this
    val look = tripLook
    return copy(
        themeId = look.color.themeId ?: themeId,
        fontScale = maxOf(fontScale, look.textSize.appScale),
        isDarkMode = look.isDark(TripModePreset.fromCode(tripModePreset)) ?: isDarkMode
    )
}
