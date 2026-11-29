package com.example.service.web

import com.example.core.designsystem.CustomGlyphId
import com.example.core.designsystem.CustomGlyphs
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.ExpressiveThemeId

object ShioriWebUiHelpers {

    fun esc(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    fun resolveIconKey(raw: String): String {
        val t = raw.trim()
        if (t.startsWith("avatar_") || t in setOf(
                "calendar", "clock", "sparkles", "camera", "check", "box", "food", "pin",
                "star", "hotel", "sticky", "wallet", "train", "gift", "receipt", "scale",
                "chat", "family", "broom", "download", "theme", "print", "search", "onsen",
                "edit", "plane", "backpack", "sweet", "car", "torii", "fireworks", "shield",
                "moon", "sun", "ai", "gamepad", "map", "taxi", "audio", "vr", "undo", "redo",
                "plus", "close", "ticket", "heart", "trash", "copy", "baby", "trophy",
                "bell", "rain", "compass", "layers", "settings", "home", "arrow_right",
                "dot_green", "dot_amber", "dot_red", "currency", "water", "sword", "brain",
                "puzzle", "dice", "stamp", "capsule", "users", "lock",
                "printer", "book_open", "code_spark", "compass_rose", "check_shield"
            )
        ) return t

        CustomGlyphs.resolveOrNull(t)?.let { id ->
            return when (id) {
                CustomGlyphId.TRAVEL_ONSEN -> "onsen"
                CustomGlyphId.FOOD_BENTO -> "food"
                CustomGlyphId.FOOD_SWEET -> "sweet"
                CustomGlyphId.TRAVEL_CAR, CustomGlyphId.TRAVEL_TAXI -> "car"
                CustomGlyphId.TRAVEL_SHINKANSEN, CustomGlyphId.TRAVEL_TRAIN -> "train"
                CustomGlyphId.TRAVEL_HOTEL -> "hotel"
                CustomGlyphId.TRAVEL_TORII -> "torii"
                CustomGlyphId.TRAVEL_FIREWORKS -> "fireworks"
                CustomGlyphId.TRAVEL_PLANE -> "plane"
                CustomGlyphId.BACKPACK -> "backpack"
                CustomGlyphId.PIN -> "pin"
                CustomGlyphId.CHECK_GREEN -> "check"
                CustomGlyphId.AVATAR_FAMILY -> "family"
                CustomGlyphId.PRINTER -> "printer"
                CustomGlyphId.BOOK_OPEN -> "book_open"
                CustomGlyphId.CODE_SPARK -> "code_spark"
                CustomGlyphId.COMPASS_ROSE -> "compass_rose"
                CustomGlyphId.CHECK_SHIELD -> "check_shield"
                else -> if (id.key.startsWith("avatar_")) "family" else "sparkles"
            }
        }
        return when {
            t.contains("温泉") || t.contains("風呂") -> "onsen"
            t.contains("飯") || t.contains("食") -> "food"
            t.contains("車") || t.contains("タクシー") -> "car"
            t.contains("新幹線") || t.contains("電車") -> "train"
            t.contains("花火") -> "fireworks"
            else -> "sparkles"
        }
    }

    fun svgIcon(key: String, sizePx: Int = 15, color: String = "currentColor"): String {
        val k = resolveIconKey(key)
        val inner = when (k) {
            "home" -> """<path d="M3 10.5L12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/>"""
            "calendar" -> """<rect x="3" y="4" width="18" height="17" rx="3"/><path d="M3 9h18M8 2v4M16 2v4"/>"""
            "clock" -> """<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>"""
            "camera" -> """<rect x="3" y="6" width="18" height="13" rx="3"/><circle cx="12" cy="12.5" r="3.5"/><path d="M8 6l1.5-2h5L16 6"/>"""
            "check" -> """<rect x="3" y="3" width="18" height="18" rx="5"/><path d="M8 12.5l2.8 2.8L16.5 9"/>"""
            "box" -> """<rect x="3" y="3" width="18" height="18" rx="5"/>"""
            "food", "food_bento" -> """<rect x="3" y="6" width="18" height="12" rx="3"/><path d="M10 6v12M14 10h4M14 14h4"/>"""
            "sweet" -> """<path d="M12 3c3 0 5 2 5 5a5 5 0 0 1-10 0c0-3 2-5 5-5z"/><path d="M9 12l3 9 3-9"/>"""
            "pin" -> """<path d="M12 21s6-5.5 6-10.5A6 6 0 1 0 6 10.5C6 15.5 12 21 12 21z"/><circle cx="12" cy="10.5" r="2.2"/>"""
            "star" -> """<polygon points="12 3 14.9 8.8 21 9.6 16.5 13.9 17.6 20 12 17 6.4 20 7.5 13.9 3 9.6 9.1 8.8"/>"""
            "hotel", "travel_hotel" -> """<rect x="4" y="3" width="16" height="18" rx="2"/><path d="M9 8h2M13 8h2M9 12h2M13 12h2M10 21v-4h4v4"/>"""
            "sticky" -> """<path d="M4 4h16v11l-5 5H4z"/><path d="M15 15v5"/>"""
            "wallet" -> """<rect x="3" y="6" width="18" height="13" rx="3"/><path d="M16 12.5h5"/>"""
            "train", "travel_shinkansen" -> """<rect x="6" y="3" width="12" height="14" rx="4"/><path d="M6 11h12M8 17l-2 4M16 17l2 4"/>"""
            "car", "taxi" -> """<path d="M5 11l2-5h10l2 5"/><rect x="3" y="11" width="18" height="6" rx="2"/><circle cx="7.5" cy="17.5" r="1.5"/><circle cx="16.5" cy="17.5" r="1.5"/>"""
            "gift" -> """<rect x="4" y="9" width="16" height="11" rx="2"/><path d="M12 9v11M4 13h16M8 9c0-2 2-3 4 0 2-3 4-2 4 0"/>"""
            "receipt" -> """<path d="M5 3h14v18l-3-2-2 2-2-2-2 2-2-2-3 2z"/><path d="M8 8h8M8 12h6"/>"""
            "scale" -> """<path d="M12 4v16M5 8h14M6 8l-2 5h4zM18 8l-2 5h4z"/>"""
            "chat" -> """<path d="M4 5h16v11H8l-4 4z"/>"""
            "family", "users", "avatar_fox", "avatar_bear", "avatar_rabbit", "avatar_panda",
            "avatar_lion", "avatar_penguin", "avatar_cat", "avatar_owl", "avatar_member" ->
                """<circle cx="9" cy="8" r="3"/><circle cx="16" cy="9" r="2.5"/><path d="M4 19c0-3 2.5-5 5-5s5 2 5 5M14 19c0-2.2 1.8-4 4-4"/>"""
            "broom" -> """<path d="M15 4l-6 6M5 14l5-4 4 4-4 6H4z"/>"""
            "download" -> """<path d="M12 4v11M8 11l4 4 4-4M4 19h16"/>"""
            "theme" -> """<circle cx="12" cy="12" r="8"/><path d="M12 4a8 8 0 0 0 0 16z" fill="$color"/>"""
            "print", "printer" -> """<rect x="6" y="4" width="12" height="5"/><rect x="4" y="9" width="16" height="7" rx="2"/><rect x="7" y="14" width="10" height="6"/>"""
            "book_open" -> """<path d="M2 5h7a3 3 0 0 1 3 3v12a2.5 2.5 0 0 0-2.5-2.5H2z"/><path d="M22 5h-7a3 3 0 0 0-3 3v12a2.5 2.5 0 0 1 2.5-2.5H22z"/>"""
            "code_spark" -> """<path d="M8 8l-4 4 4 4M16 8l4 4-4 4M13.5 5l-3 14"/>"""
            "compass_rose" -> """<circle cx="12" cy="12" r="9"/><polygon points="12 5 14 10 19 12 14 14 12 19 10 14 5 12 10 10"/>"""
            "check_shield" -> """<path d="M12 3l7 3v5c0 4.5-3 8.5-7 10-4-1.5-7-5.5-7-10V6z"/><path d="M9 12l2 2 4-4"/>"""
            "search" -> """<circle cx="11" cy="11" r="6.5"/><path d="M16 16l4 4"/>"""
            "onsen", "travel_onsen" -> """<path d="M7 9c0-2 1.5-3 1.5-5M12 8c0-2 1.5-3 1.5-5M17 9c0-2 1.5-3 1.5-5"/><path d="M4 14a8 6 0 0 0 16 0z"/>"""
            "edit" -> """<path d="M4 20h4l10.5-10.5a2.1 2.1 0 0 0-3-3L5 17z"/>"""
            "plane" -> """<path d="M3 14l18-9-7 16-3-6z"/>"""
            "backpack" -> """<rect x="6" y="6" width="12" height="14" rx="4"/><path d="M9 6V4h6v2M9 14h6"/>"""
            "torii" -> """<path d="M3 6h18M5 9h14M7 9v11M17 9v11M12 6v3"/>"""
            "fireworks" -> """<circle cx="12" cy="12" r="2"/><path d="M12 3v4M12 17v4M3 12h4M17 12h4M5.6 5.6l2.8 2.8M15.6 15.6l2.8 2.8M18.4 5.6l-2.8 2.8M8.4 15.6l-2.8 2.8"/>"""
            "shield" -> """<path d="M12 3l7 3v5c0 4.5-3 8.5-7 10-4-1.5-7-5.5-7-10V6z"/>"""
            "moon" -> """<path d="M19 14.5A7.5 7.5 0 1 1 9.5 5a6 6 0 0 0 9.5 9.5z"/>"""
            "sun" -> """<circle cx="12" cy="12" r="4"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3M4.9 4.9l2.1 2.1M17 17l2.1 2.1M19.1 4.9L17 7M7 17l-2.1 2.1"/>"""
            "rain" -> """<path d="M6 14h11a4 4 0 0 0 .5-7.9A5.5 5.5 0 0 0 7 7a3.5 3.5 0 0 0-1 7z"/><path d="M8 17l-1 3M12 17l-1 3M16 17l-1 3"/>"""
            "ai", "brain" -> """<rect x="5" y="6" width="14" height="12" rx="4"/><circle cx="9.5" cy="12" r="1.2"/><circle cx="14.5" cy="12" r="1.2"/><path d="M12 3v3M3 12h2M19 12h2"/>"""
            "gamepad" -> """<rect x="3" y="8" width="18" height="10" rx="4"/><path d="M7 13h4M9 11v4"/><circle cx="15.5" cy="12" r="1"/><circle cx="17.5" cy="14" r="1"/>"""
            "map", "compass" -> """<circle cx="12" cy="12" r="9"/><polygon points="15.5 8.5 13 13 8.5 15.5 11 11"/>"""
            "audio" -> """<polygon points="4 10 8 10 13 5 13 19 8 14 4 14"/><path d="M16.5 8.5a5 5 0 0 1 0 7M19 6a8.5 8.5 0 0 1 0 12"/>"""
            "vr" -> """<rect x="2" y="7" width="20" height="10" rx="3"/><path d="M2 12h4l2 2h8l2-2h4"/>"""
            "undo" -> """<path d="M9 14L4 9l5-5"/><path d="M4 9h10.5a5.5 5.5 0 0 1 0 11H11"/>"""
            "redo" -> """<path d="M15 14l5-5-5-5"/><path d="M20 9H9.5a5.5 5.5 0 0 0 0 11H13"/>"""
            "plus" -> """<path d="M12 5v14M5 12h14"/>"""
            "close" -> """<path d="M6 6l12 12M18 6L6 18"/>"""
            "ticket" -> """<path d="M4 7h16v3a2 2 0 0 0 0 4v3H4v-3a2 2 0 0 0 0-4z"/><path d="M10 7v10"/>"""
            "heart" -> """<path d="M12 20s-7-4.5-7-9.5A4 4 0 0 1 12 7.5 4 4 0 0 1 19 10.5C19 15.5 12 20 12 20z"/>"""
            "trash" -> """<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/>"""
            "copy" -> """<rect x="9" y="9" width="11" height="11" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/>"""
            "baby" -> """<circle cx="12" cy="11" r="6"/><path d="M9.5 10.5h.01M14.5 10.5h.01M10 14a2.5 2.5 0 0 0 4 0M12 5V3"/>"""
            "trophy" -> """<path d="M7 4h10v6a5 5 0 0 1-10 0z"/><path d="M12 15v5M8 20h8M7 6H4v3a3 3 0 0 0 3 3M17 6h3v3a3 3 0 0 1-3 3"/>"""
            "bell" -> """<path d="M18 8a6 6 0 0 0-12 0c0 7-3 8-3 8h18s-3-1-3-8"/><path d="M10.3 20a2 2 0 0 0 3.4 0"/>"""
            "layers" -> """<polygon points="12 3 21 8 12 13 3 8"/><path d="M3 13l9 5 9-5"/>"""
            "settings" -> """<circle cx="12" cy="12" r="3.2"/><path d="M12 3v2M12 19v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M3 12h2M19 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>"""
            "currency" -> """<circle cx="12" cy="12" r="9"/><path d="M9 8l3 4 3-4M12 12v6M9 14h6"/>"""
            "water" -> """<path d="M12 3s6 6.5 6 11a6 6 0 1 1-12 0c0-4.5 6-11 6-11z"/>"""
            "sword" -> """<path d="M14.5 4.5L19.5 9.5 9 20H4v-5zM13 6l5 5"/>"""
            "puzzle" -> """<rect x="4" y="4" width="16" height="16" rx="3"/><path d="M12 4v16M4 12h16"/>"""
            "dice" -> """<rect x="4" y="4" width="16" height="16" rx="4"/><circle cx="9" cy="9" r="1.2" fill="$color"/><circle cx="15" cy="9" r="1.2" fill="$color"/><circle cx="9" cy="15" r="1.2" fill="$color"/><circle cx="15" cy="15" r="1.2" fill="$color"/><circle cx="12" cy="12" r="1.2" fill="$color"/>"""
            "stamp" -> """<circle cx="12" cy="12" r="8" stroke-dasharray="2 2"/><path d="M8.5 12.5l2.5 2.5 4.5-5"/>"""
            "capsule" -> """<rect x="6" y="4" width="12" height="16" rx="6"/><path d="M6 12h12"/>"""
            "lock" -> """<rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/>"""
            "refresh" -> """<path d="M21 12a9 9 0 1 1-2.64-6.36"/><polyline points="21 3 21 9 15 9"/>"""
            "arrow_right" -> """<path d="M5 12h14M13 6l6 6-6 6"/>"""
            "apps" -> """<rect x="4" y="4" width="6" height="6" rx="1.5"/><rect x="14" y="4" width="6" height="6" rx="1.5"/><rect x="4" y="14" width="6" height="6" rx="1.5"/><rect x="14" y="14" width="6" height="6" rx="1.5"/>"""
            "globe" -> """<circle cx="12" cy="12" r="9"/><path d="M3.5 9h17M3.5 15h17M12 3a13 13 0 0 1 0 18M12 3a13 13 0 0 0 0 18"/>"""
            "menu" -> """<path d="M4 7h16M4 12h16M4 17h16"/>"""
            "menu_open" -> """<path d="M4 7h12M4 12h16M4 17h12M19 9l-3 3 3 3"/>"""
            "expand" -> """<path d="M6 9l6 6 6-6"/>"""
            "warn" -> """<path d="M12 3L2 20h20z"/><path d="M12 10v4M12 17h.01"/>"""
            "dot_green" -> """<circle cx="12" cy="12" r="7" fill="#10b981" stroke="none"/>"""
            "dot_amber" -> """<circle cx="12" cy="12" r="7" fill="#f59e0b" stroke="none"/>"""
            "dot_red" -> """<circle cx="12" cy="12" r="7" fill="#ef4444" stroke="none"/>"""
            else -> """<path d="M12 3l2.2 6.8L21 12l-6.8 2.2L12 21l-2.2-6.8L3 12l6.8-2.2z"/>"""
        }
        return """<svg class="ic" width="$sizePx" height="$sizePx" viewBox="0 0 24 24" fill="none" stroke="$color" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">$inner</svg>"""
    }

    fun medallionIcon(key: String, sizePx: Int = 34): String {
        val iconSize = (sizePx * 0.54f).toInt().coerceAtLeast(13)
        return """
        <span class="medallion-badge" style="width:${sizePx}px;height:${sizePx}px;" aria-hidden="true">
            <svg class="medallion-bg" viewBox="0 0 40 40" width="$sizePx" height="$sizePx">
                <path d="M20 2.5C22.6 2.5 24.4 5.2 26.8 6.1C29.2 7 32.3 5.7 34.1 7.6C36 9.4 34.7 12.5 35.6 14.9C36.5 17.3 39.2 19.1 39.2 21.7C39.2 24.3 36.2 25.8 35.1 28.2C34 30.5 35 33.8 32.9 35.4C30.8 37.1 27.8 35.5 25.3 36.3C22.9 37 21.3 39.5 18.7 39.2C16.1 38.9 14.9 36 12.5 35C10.1 34 6.9 35.1 5.1 33.1C3.4 31.1 4.9 28.1 4.1 25.6C3.3 23.2 0.8 21.4 1 18.8C1.3 16.2 4.1 14.8 5.2 12.5C6.3 10.2 5.2 6.9 7.2 5.2C9.2 3.5 12.3 5 14.8 4.2C17.2 3.4 17.4 2.5 20 2.5Z" fill="var(--accent-soft)" stroke="var(--card-border)" stroke-width="1"/>
            </svg>
            <span class="medallion-fg">${svgIcon(key, iconSize, "var(--accent)")}</span>
        </span>
        """.trimIndent()
    }

    fun waveProgressBar(percent: Int, heightPx: Int = 11): String {
        val clamped = percent.coerceIn(0, 100)
        return """
        <div class="wave-progress-wrap" style="height:${heightPx}px;" role="progressbar" aria-valuenow="$clamped" aria-valuemin="0" aria-valuemax="100">
            <div class="wave-progress-track"></div>
            <div class="wave-progress-fill" style="width:${clamped}%">
                <svg class="wave-svg" viewBox="0 0 120 12" preserveAspectRatio="none">
                    <path d="M0 6 Q 7.5 1 15 6 T 30 6 T 45 6 T 60 6 T 75 6 T 90 6 T 105 6 T 120 6" fill="none" stroke="rgba(255,255,255,0.65)" stroke-width="2.2" stroke-linecap="round"/>
                </svg>
            </div>
        </div>
        """.trimIndent()
    }

    fun circularWaveRing(percent: Int, sizePx: Int = 56): String {
        val clamped = percent.coerceIn(0, 100)
        val r = 21
        val circumference = 131.95
        val offset = circumference * (1.0 - clamped / 100.0)
        return """
        <div class="wave-ring-box" style="width:${sizePx}px;height:${sizePx}px;">
            <svg viewBox="0 0 52 52" width="$sizePx" height="$sizePx">
                <defs>
                    <linearGradient id="ringGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                        <stop offset="0%" stop-color="var(--accent)"/>
                        <stop offset="50%" stop-color="var(--accent-2)"/>
                        <stop offset="100%" stop-color="var(--accent-3)"/>
                    </linearGradient>
                </defs>
                <circle cx="26" cy="26" r="$r" fill="none" stroke="var(--accent-soft)" stroke-width="5"/>
                <circle cx="26" cy="26" r="$r" fill="none" stroke="url(#ringGrad)" stroke-width="5" stroke-linecap="round"
                    stroke-dasharray="$circumference" stroke-dashoffset="${"%.2f".format(offset)}"
                    transform="rotate(-90 26 26)" style="transition:stroke-dashoffset .55s cubic-bezier(.22,1,.36,1);"/>
            </svg>
            <span class="wave-ring-label">${clamped}%</span>
        </div>
        """.trimIndent()
    }
}

object ShioriWebCss {

    fun buildCss(prefs: AppPreferencesState, templateId: Int, customColor: String): String {
        val escCustom = ShioriWebUiHelpers.esc(customColor.ifBlank { "#FFF8E1" })

        val (lightBg, darkBg, accent1, accent2, accent3) = when (prefs.themeId) {
            ExpressiveThemeId.TAISHO_ROMAN -> ThemePaletteCss(
                lightMesh = "linear-gradient(130deg, #FDE68A 0%, #FECDD3 34%, #CCFBF1 68%, #FEF3C7 100%)",
                darkMesh = "linear-gradient(130deg, #451A03 0%, #7F1D1D 36%, #134E4A 68%, #1C1917 100%)",
                accent1 = "#D97706",
                accent2 = "#E11D48",
                accent3 = "#0D9488"
            )
            ExpressiveThemeId.CYBER_NEON -> ThemePaletteCss(
                lightMesh = "linear-gradient(130deg, #A5F3FC 0%, #DDD6FE 34%, #BAE6FD 68%, #A7F3D0 100%)",
                darkMesh = "linear-gradient(130deg, #083344 0%, #3B0764 36%, #064E3B 68%, #090D16 100%)",
                accent1 = "#06B6D4",
                accent2 = "#7C3AED",
                accent3 = "#2563EB"
            )
            ExpressiveThemeId.FOREST_PICNIC -> ThemePaletteCss(
                lightMesh = "linear-gradient(130deg, #A7F3D0 0%, #FEF08A 34%, #BAE6FD 68%, #DCFCE7 100%)",
                darkMesh = "linear-gradient(130deg, #064E3B 0%, #14532D 36%, #713F12 68%, #0A1612 100%)",
                accent1 = "#059669",
                accent2 = "#0D9488",
                accent3 = "#D97706"
            )
            ExpressiveThemeId.COSMIC_SPACE -> ThemePaletteCss(
                lightMesh = "linear-gradient(130deg, #C7D2FE 0%, #BAE6FD 34%, #E0E7FF 68%, #F3E8FF 100%)",
                darkMesh = "linear-gradient(130deg, #0F172A 0%, #1E1B4B 36%, #0C4A6E 68%, #020617 100%)",
                accent1 = "#3730A3",
                accent2 = "#6366F1",
                accent3 = "#0284C7"
            )
            ExpressiveThemeId.SUNSET_RESORT -> ThemePaletteCss(
                lightMesh = "linear-gradient(130deg, #FFEDD5 0%, #FECDD3 34%, #FEF3C7 68%, #CFFAFE 100%)",
                darkMesh = "linear-gradient(130deg, #431407 0%, #881337 36%, #164E63 68%, #0F172A 100%)",
                accent1 = "#EA580C",
                accent2 = "#F43F5E",
                accent3 = "#0891B2"
            )
            ExpressiveThemeId.KYOTO_MATCHA -> ThemePaletteCss(
                lightMesh = "linear-gradient(130deg, #ECFCCB 0%, #FEF3C7 34%, #D1FAE5 68%, #F5F5F4 100%)",
                darkMesh = "linear-gradient(130deg, #1A2E05 0%, #3F6212 36%, #78350F 68%, #111827 100%)",
                accent1 = "#3F6212",
                accent2 = "#B45309",
                accent3 = "#15803D"
            )
            ExpressiveThemeId.SAKURA_INDIGO -> ThemePaletteCss(
                lightMesh = when (templateId) {
                    1 -> "linear-gradient(130deg, #FFE4E6 0%, #FDE68A 35%, #FCE7F3 70%, #FFE4E6 100%)"
                    2 -> "linear-gradient(130deg, #CFFAFE 0%, #E0E7FF 35%, #F3E8FF 70%, #CCFBF1 100%)"
                    3 -> "linear-gradient(130deg, #D1FAE5 0%, #FEF3C7 35%, #E0F2FE 70%, #DCFCE7 100%)"
                    else -> "linear-gradient(130deg, $escCustom 0%, #DCE4FF 34%, #FCE0F3 68%, #CFFAFE 100%)"
                },
                darkMesh = "linear-gradient(130deg, #1E1B4B 0%, #4C1D95 36%, #831843 68%, #0F172A 100%)",
                accent1 = "#4F46E5",
                accent2 = "#9333EA",
                accent3 = "#EC4899"
            )
        }

        val speedSec = (16f / prefs.gradientFlowSpeed.coerceIn(0.4f, 2.5f)).coerceIn(5f, 36f)
        val orbSpeedSec = (speedSec * 1.15f).coerceIn(6f, 40f)
        val flowAnimation = if (prefs.flowingGradientsEnabled) "auroraFlow ${speedSec}s ease-in-out infinite" else "none"
        val orbAnim1 = if (prefs.flowingGradientsEnabled) "orbFloat1 ${orbSpeedSec}s ease-in-out infinite alternate" else "none"
        val orbAnim2 = if (prefs.flowingGradientsEnabled) "orbFloat2 ${(orbSpeedSec * 1.22f)}s ease-in-out infinite alternate" else "none"
        val orbAnim3 = if (prefs.flowingGradientsEnabled) "orbFloat3 ${(orbSpeedSec * 0.88f)}s ease-in-out infinite alternate" else "none"
        val baseFontPx = (15f * prefs.fontScale.coerceIn(0.85f, 1.30f))

        return """
        :root {
            --bg-mesh: $lightBg;
            --text: #0f172a;
            --muted: #475569;
            --card-bg: rgba(255, 255, 255, 0.74);
            --card-strong: rgba(255, 255, 255, 0.90);
            --card-border: rgba(255, 255, 255, 0.94);
            --specular-top: rgba(255, 255, 255, 0.86);
            --row-bg: rgba(255, 255, 255, 0.76);
            --accent: $accent1;
            --accent-2: $accent2;
            --accent-3: $accent3;
            --accent-soft: rgba(79, 70, 229, 0.13);
            --input-bg: rgba(255, 255, 255, 0.94);
            --input-border: rgba(148, 163, 184, 0.48);
            --shadow: 0 14px 36px rgba(15, 23, 42, 0.10);
            --orb-alpha: 0.34;
            --success: #10b981;
            --warning: #f59e0b;
            --danger: #ef4444;
            font-size: ${baseFontPx}px;
            font-family: -apple-system, BlinkMacSystemFont, "M PLUS Rounded 1c", "Hiragino Maru Gothic ProN", "Yu Gothic", sans-serif;
        }
        html.dark {
            --bg-mesh: $darkBg;
            --text: #f8fafc;
            --muted: #cbd5e1;
            --card-bg: rgba(23, 32, 56, 0.74);
            --card-strong: rgba(30, 41, 70, 0.90);
            --card-border: rgba(165, 180, 252, 0.32);
            --specular-top: rgba(165, 180, 252, 0.28);
            --row-bg: rgba(30, 41, 59, 0.82);
            --accent: $accent1;
            --accent-2: $accent2;
            --accent-3: $accent3;
            --accent-soft: rgba(129, 140, 248, 0.22);
            --input-bg: rgba(15, 23, 42, 0.90);
            --input-border: rgba(148, 163, 184, 0.34);
            --shadow: 0 18px 42px rgba(0, 0, 0, 0.45);
            --orb-alpha: 0.36;
        }
        html.oled {
            --bg-mesh: linear-gradient(135deg, #000000 0%, #050811 50%, #000000 100%);
            --card-bg: rgba(8, 10, 18, 0.90);
            --card-strong: rgba(14, 18, 28, 0.96);
            --row-bg: rgba(15, 20, 32, 0.92);
            --orb-alpha: 0.22;
        }
        * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
        .ic { vertical-align: -0.18em; display: inline-block; flex-shrink: 0; }
        @keyframes auroraFlow {
            0% { background-position: 0% 50%; }
            50% { background-position: 100% 50%; }
            100% { background-position: 0% 50%; }
        }
        @keyframes orbFloat1 {
            0% { transform: translate(0, 0) scale(1); }
            100% { transform: translate(12vw, 10vh) scale(1.16); }
        }
        @keyframes orbFloat2 {
            0% { transform: translate(0, 0) scale(1.06); }
            100% { transform: translate(-14vw, -8vh) scale(0.92); }
        }
        @keyframes orbFloat3 {
            0% { transform: translate(0, 0) scale(0.94); }
            100% { transform: translate(-8vw, 12vh) scale(1.12); }
        }
        @keyframes islandPulse {
            0%, 100% { transform: scale(0.85); opacity: 0.85; }
            50% { transform: scale(1.28); opacity: 1; }
        }
        @keyframes slideInRight {
            from { opacity: 0; transform: translateX(28px) scale(0.968); }
            to { opacity: 1; transform: translateX(0) scale(1); }
        }
        @keyframes slideInLeft {
            from { opacity: 0; transform: translateX(-28px) scale(0.968); }
            to { opacity: 1; transform: translateX(0) scale(1); }
        }
        @keyframes dialogPopIn {
            from { opacity: 0; transform: scale(0.91) translateY(12px); }
            to { opacity: 1; transform: scale(1) translateY(0); }
        }
        @keyframes waveSlide {
            0% { transform: translateX(0); }
            100% { transform: translateX(-30px); }
        }
        body {
            margin: 0;
            padding: 10px 12px 92px 12px;
            min-height: 100vh;
            color: var(--text);
            background: var(--bg-mesh);
            background-size: 240% 240%;
            animation: $flowAnimation;
            transition: color .24s ease;
            overflow-x: hidden;
        }
        .aurora-orbs {
            position: fixed;
            inset: 0;
            pointer-events: none;
            z-index: 0;
            overflow: hidden;
        }
        .aurora-orbs .orb {
            position: absolute;
            border-radius: 50%;
            filter: blur(42px);
            opacity: var(--orb-alpha);
            will-change: transform;
        }
        .aurora-orbs .orb-1 {
            width: 58vw; height: 58vw; max-width: 520px; max-height: 520px;
            top: -12vh; left: -10vw;
            background: radial-gradient(circle, var(--accent) 0%, transparent 72%);
            animation: $orbAnim1;
        }
        .aurora-orbs .orb-2 {
            width: 62vw; height: 62vw; max-width: 560px; max-height: 560px;
            top: 28vh; right: -16vw;
            background: radial-gradient(circle, var(--accent-2) 0%, transparent 72%);
            animation: $orbAnim2;
        }
        .aurora-orbs .orb-3 {
            width: 54vw; height: 54vw; max-width: 480px; max-height: 480px;
            bottom: -14vh; left: 18vw;
            background: radial-gradient(circle, var(--accent-3) 0%, transparent 72%);
            animation: $orbAnim3;
        }
        #shioriRoot { position: relative; z-index: 1; }
        body.strobe-flash {
            animation: sosStrobe 0.25s infinite !important;
        }
        @keyframes sosStrobe {
            0%, 49% { background: #ffffff !important; color: #000000 !important; }
            50%, 100% { background: #ef4444 !important; color: #ffffff !important; }
        }
        /* Dynamic Liquid Top Island */
        .topbar.dynamic-island {
            position: sticky; top: 8px; z-index: 45;
            max-width: 1260px; margin: 0 auto 14px auto;
            background: var(--card-strong);
            backdrop-filter: blur(26px); -webkit-backdrop-filter: blur(26px);
            border: 1.5px solid var(--card-border);
            border-radius: 32px;
            padding: 8px 14px;
            box-shadow: 0 10px 30px rgba(15, 23, 42, 0.12), inset 0 1.5px 0 var(--specular-top);
            display: flex; flex-direction: column; gap: 6px;
            transition: border-radius .36s cubic-bezier(0.34, 1.56, 0.64, 1), box-shadow .34s ease, transform .24s cubic-bezier(.22,1,.36,1);
        }
        .topbar.dynamic-island.expanded {
            border-radius: 28px;
            box-shadow: 0 18px 44px rgba(79, 70, 229, 0.16), inset 0 1.5px 0 var(--specular-top);
        }
        .island-top-row { display: flex; flex-wrap: nowrap; gap: 8px; align-items: center; justify-content: space-between; }
        .island-trigger {
            flex: 1; min-width: 0; display: flex; align-items: center; gap: 9px;
            padding: 4px 8px; border-radius: 18px; border: none; background: transparent;
            color: var(--text); text-align: left; cursor: pointer;
            transition: background .2s ease, transform .18s cubic-bezier(0.34, 1.56, 0.64, 1);
        }
        .island-trigger:hover { background: var(--accent-soft); }
        .island-trigger:active { transform: scale(0.975); }
        .island-title-stack { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 2px; }
        .island-title-line { display: flex; align-items: center; gap: 6px; min-width: 0; }
        .island-title-text {
            font-weight: 800; font-size: 0.96rem; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
        }
        .island-days-pill {
            background: linear-gradient(135deg, var(--accent), var(--accent-2)); color: #fff; border-radius: 10px;
            padding: 2px 7px; font-size: 0.68rem; font-weight: 800; white-space: nowrap; flex-shrink: 0;
        }
        .island-subline {
            display: flex; align-items: center; gap: 6px; font-size: 0.76rem; color: var(--accent);
            white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
        }
        .island-chevron { transition: transform .34s cubic-bezier(0.34, 1.56, 0.64, 1); flex-shrink: 0; color: var(--muted); }
        .topbar.dynamic-island.expanded .island-chevron { transform: rotate(180deg); }
        .island-quick-actions { display: flex; align-items: center; gap: 2px; flex-shrink: 0; }
        .island-icon-act {
            width: 44px; height: 44px; border-radius: 14px; border: none; background: transparent;
            color: var(--text); display: inline-flex; align-items: center; justify-content: center; cursor: pointer;
            transition: background .18s ease, transform .18s cubic-bezier(0.34, 1.56, 0.64, 1), border-radius .18s ease;
        }
        .island-icon-act:hover { background: var(--accent-soft); }
        .island-icon-act:active { transform: scale(0.88); border-radius: 11px; }
        .island-icon-act:disabled { opacity: 0.35; cursor: not-allowed; }
        .island-body {
            display: grid; grid-template-rows: 0fr; opacity: 0;
            transition: grid-template-rows .38s cubic-bezier(.22,1,.36,1), opacity .28s ease;
        }
        .topbar.dynamic-island.expanded .island-body {
            grid-template-rows: 1fr; opacity: 1;
        }
        .island-body-inner { overflow: hidden; display: flex; flex-direction: column; gap: 10px; padding-top: 6px; }
        .island-divider { height: 1px; background: var(--card-border); opacity: 0.75; }
        .topbar-row { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; justify-content: space-between; }
        .live-dot {
            width: 9px; height: 9px; border-radius: 99px; background: #10b981;
            box-shadow: 0 0 10px #10b981; display: inline-block; flex-shrink: 0;
            animation: islandPulse 1.8s ease-in-out infinite;
        }
        .search-input {
            flex: 1; min-width: 180px; padding: 8px 14px;
            border-radius: 999px; border: 1px solid var(--input-border);
            background: var(--input-bg); color: var(--text); font-size: 0.9rem;
        }
        .icon-btn, .fam-pill, .chip-btn {
            display: inline-flex; align-items: center; gap: 5px;
            padding: 7px 12px; min-height: 36px;
            border-radius: 999px; border: 1px solid var(--card-border);
            background: var(--accent-soft); color: var(--text); font-weight: 700;
            font-size: 0.8rem; cursor: pointer; text-decoration: none; white-space: nowrap;
            transition: transform .16s cubic-bezier(.22,1,.36,1), border-radius .18s ease, background .2s ease;
        }
        .icon-btn:active, .fam-pill:active, .chip-btn:active, .primary-btn:active, .subtab-btn:active {
            transform: scale(0.95);
            border-radius: 14px;
        }
        .chip-btn.active, .chip-btn.active-plan, .subtab-btn.active {
            background: linear-gradient(135deg, var(--accent), var(--accent-2)) !important;
            color: #fff !important;
            border-color: transparent !important;
            box-shadow: 0 4px 14px rgba(79, 70, 229, 0.25);
        }
        .icon-btn:disabled, .chip-btn:disabled { opacity: 0.45; cursor: not-allowed; }
        .primary-btn {
            display: inline-flex; align-items: center; justify-content: center; gap: 6px;
            padding: 10px 18px; min-height: 42px;
            border-radius: 22px; border: none;
            background: linear-gradient(135deg, var(--accent), var(--accent-2), var(--accent-3));
            background-size: 180% 180%;
            color: #fff; font-weight: 800; font-size: 0.88rem; cursor: pointer; text-decoration: none;
            box-shadow: 0 6px 18px rgba(79, 70, 229, 0.28);
            transition: transform .16s cubic-bezier(.22,1,.36,1), border-radius .18s ease, box-shadow .2s ease;
        }
        .danger-btn {
            display: inline-flex; align-items: center; gap: 5px;
            padding: 7px 12px; min-height: 36px; border-radius: 14px; border: 1px solid rgba(239,68,68,0.4);
            background: rgba(239,68,68,0.14); color: #ef4444; font-weight: 800;
            font-size: 0.8rem; cursor: pointer; text-decoration: none; white-space: nowrap;
            transition: transform .15s ease;
        }
        .danger-btn:active { transform: scale(0.95); }
        .app-shell {
            max-width: 1260px;
            margin: 0 auto;
            display: flex;
            flex-direction: column;
            gap: 14px;
        }
        .nav-rail { display: none; }
        /* Liquid Glass Floating Pill-Morph Bottom Dock */
        .bottom-dock {
            position: fixed; bottom: 10px; left: 10px; right: 10px; z-index: 50;
            background: var(--card-strong);
            backdrop-filter: blur(24px); -webkit-backdrop-filter: blur(24px);
            border: 1.5px solid var(--card-border);
            border-radius: 34px;
            padding: 6px 8px;
            box-shadow: 0 12px 32px rgba(79, 70, 229, 0.22), inset 0 1px 0 var(--specular-top);
            display: flex; gap: 4px; overflow-x: auto; scrollbar-width: none;
            align-items: center; justify-content: flex-start;
        }
        .bottom-dock::-webkit-scrollbar { display: none; }
        .dock-tab {
            flex: 0 0 auto;
            min-height: 48px; min-width: 48px;
            display: inline-flex; flex-direction: row; align-items: center; justify-content: center;
            padding: 8px 13px; border-radius: 18px; border: none;
            background: rgba(148, 163, 184, 0.08); color: var(--muted);
            font-size: 0.8rem; font-weight: 800; cursor: pointer;
            transition: transform .2s cubic-bezier(0.34, 1.56, 0.64, 1), border-radius .28s cubic-bezier(0.34, 1.56, 0.64, 1), background .24s ease, color .2s ease;
        }
        .dock-tab:active { transform: scale(0.90); border-radius: 12px; }
        .dock-tab .dock-label {
            display: inline-block; max-width: 0; opacity: 0; overflow: hidden; white-space: nowrap;
            transition: max-width .32s cubic-bezier(0.34, 1.56, 0.64, 1), opacity .22s ease, margin .24s ease;
        }
        .dock-tab.active {
            border-radius: 26px;
            background: linear-gradient(135deg, var(--accent), var(--accent-2), var(--accent-3));
            background-size: 160% 160%;
            color: #fff;
            box-shadow: 0 6px 18px rgba(79, 70, 229, 0.34);
        }
        .dock-tab.active .dock-label {
            max-width: 110px; opacity: 1; margin-left: 6px;
        }
        .main-content { flex: 1; min-width: 0; }
        .tab-pane { display: none; }
        .tab-pane.active { display: block; }
        .tab-pane.active.anim-right, .subtab-panel.active.anim-right { animation: slideInRight .28s cubic-bezier(0.22, 1, 0.36, 1); }
        .tab-pane.active.anim-left, .subtab-panel.active.anim-left { animation: slideInLeft .28s cubic-bezier(0.22, 1, 0.36, 1); }
        /* M3 Expressive Segmented Subtab Track */
        .subtab-bar {
            display: inline-flex; flex-wrap: wrap; gap: 6px; margin-bottom: 14px;
            padding: 5px; border-radius: 24px;
            background: var(--card-bg); border: 1px solid var(--card-border);
            backdrop-filter: blur(18px);
        }
        .subtab-btn {
            display: inline-flex; align-items: center; gap: 6px;
            padding: 8px 14px; min-height: 40px; border-radius: 18px; border: 1px solid transparent;
            background: transparent; color: var(--text); font-size: 0.82rem; font-weight: 800; cursor: pointer;
            transition: all .24s cubic-bezier(0.34, 1.56, 0.64, 1);
        }
        .subtab-btn:hover { background: var(--accent-soft); }
        .subtab-panel { display: none; }
        .subtab-panel.active { display: block; }
        .bento-grid { display: flex; flex-direction: column; gap: 14px; }
        @media (min-width: 780px) {
            body { padding: 14px 20px 32px 20px; }
            .app-shell {
                display: grid;
                grid-template-columns: 226px minmax(0, 1fr);
                gap: 18px;
                align-items: start;
                transition: grid-template-columns .28s cubic-bezier(.22,1,.36,1);
            }
            .app-shell.rail-collapsed {
                grid-template-columns: 76px minmax(0, 1fr);
            }
            .bottom-dock { display: none; }
            .nav-rail {
                display: flex; flex-direction: column; gap: 6px;
                position: sticky; top: 96px;
                background: var(--card-strong);
                backdrop-filter: blur(22px);
                border: 1.5px solid var(--card-border);
                border-radius: 28px;
                padding: 10px;
                box-shadow: var(--shadow), inset 0 1px 0 var(--specular-top);
                overflow: hidden;
            }
            .rail-toggle-btn {
                display: flex; align-items: center; justify-content: flex-start; gap: 10px;
                padding: 10px 12px; min-height: 44px; border-radius: 18px; border: none;
                background: transparent; color: var(--text); cursor: pointer; font-weight: 800; font-size: 0.84rem;
            }
            .rail-toggle-btn:hover { background: var(--accent-soft); }
            .rail-tab {
                display: flex; align-items: center; gap: 10px;
                padding: 11px 14px; min-height: 46px; border-radius: 20px; border: none;
                background: transparent; color: var(--text); font-weight: 800; font-size: 0.88rem;
                cursor: pointer; text-align: left; width: 100%; white-space: nowrap;
                transition: transform .18s cubic-bezier(0.34, 1.56, 0.64, 1), background .2s ease;
            }
            .rail-tab:hover { background: var(--accent-soft); }
            .rail-tab:active { transform: scale(0.96); }
            .rail-tab.active {
                background: linear-gradient(135deg, var(--accent), var(--accent-2));
                color: #fff; box-shadow: 0 6px 16px rgba(79,70,229,0.28);
            }
            .nav-rail.collapsed .rail-tab span, .nav-rail.collapsed .rail-toggle-btn span { display: none; }
            .nav-rail.collapsed .rail-tab, .nav-rail.collapsed .rail-toggle-btn { justify-content: center; padding: 11px 8px; }
            .bento-grid {
                display: grid;
                grid-template-columns: repeat(2, minmax(0, 1fr));
                gap: 16px;
                align-items: start;
            }
            .bento-full { grid-column: 1 / -1; }
        }
        /* Liquid Glass Cards + Top Specular Sheen */
        .hero, .glass-card {
            position: relative;
            background: var(--card-bg);
            backdrop-filter: blur(22px); -webkit-backdrop-filter: blur(22px);
            border: 1.5px solid var(--card-border);
            border-radius: 28px;
            padding: 18px 20px;
            box-shadow: var(--shadow), inset 0 1.5px 0 var(--specular-top);
            transition: transform .22s cubic-bezier(.22,1,.36,1), box-shadow .24s ease;
        }
        .glass-card::before {
            content: "";
            position: absolute;
            top: 0; left: 22px; right: 22px; height: 1.5px;
            border-radius: 999px;
            background: linear-gradient(90deg, transparent, var(--specular-top), transparent);
            pointer-events: none;
        }
        @media (hover: hover) {
            .glass-card:hover { transform: translateY(-2px); }
        }
        button:focus-visible, input:focus-visible, select:focus-visible, a:focus-visible, textarea:focus-visible {
            outline: 2.5px solid var(--accent);
            outline-offset: 2px;
        }
        .hero { border-radius: 34px; padding: 0; overflow: hidden; }
        .hero-cover {
            position: relative; min-height: 170px; padding: 20px;
            display: flex; flex-direction: column; justify-content: flex-end; gap: 8px;
            background: linear-gradient(160deg, rgba(15,23,42,0.22) 0%, rgba(15,23,42,0.82) 100%),
                        linear-gradient(125deg, var(--accent) 0%, var(--accent-2) 52%, var(--accent-3) 100%);
            color: #fff;
            overflow: hidden;
        }
        .hero-cover-art {
            position: absolute; inset: 0; pointer-events: none; opacity: 0.35;
        }
        .hero-cover-content { position: relative; z-index: 1; }
        .hero-cover h1 { margin: 6px 0 4px 0; font-size: 1.48rem; letter-spacing: -0.02em; color: #fff; display:flex; align-items:center; gap:8px; flex-wrap:wrap; }
        .hero-cover .hero-sub { font-size: 0.86rem; color: rgba(255,255,255,0.88); }
        .hero-cover .chip { background: rgba(255,255,255,0.18); color: #fff; border: 1px solid rgba(255,255,255,0.28); }
        .hero-body { padding: 16px 20px 18px 20px; }
        .meta { color: var(--muted); font-size: 0.9rem; line-height: 1.6; }
        .plan-switcher { display:flex; flex-wrap:wrap; align-items:center; gap:7px; margin-top:10px; padding-top:10px; border-top:1px solid var(--card-border); }
        .sec-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; gap: 8px; flex-wrap: wrap; }
        .sec-head h2, .sec-head h3 { margin: 0; font-size: 1.06rem; display:flex; align-items:center; gap:8px; }
        .medallion-badge {
            position: relative; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0;
        }
        .medallion-bg { position: absolute; inset: 0; }
        .medallion-fg { position: relative; z-index: 1; display: inline-flex; align-items: center; justify-content: center; }
        /* Expressive Wavy Progress + Ring */
        .wave-progress-wrap {
            position: relative; width: 100%; border-radius: 999px; overflow: hidden; margin: 8px 0;
        }
        .wave-progress-track {
            position: absolute; inset: 0; background: var(--accent-soft); border-radius: 999px;
        }
        .wave-progress-fill {
            position: relative; height: 100%; border-radius: 999px; overflow: hidden;
            background: linear-gradient(90deg, var(--accent), var(--accent-2), var(--accent-3));
            transition: width .45s cubic-bezier(.22,1,.36,1);
        }
        .wave-svg {
            position: absolute; top: 0; left: 0; width: 150px; height: 100%;
            animation: waveSlide 2.2s linear infinite;
        }
        .wave-ring-box {
            position: relative; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0;
        }
        .wave-ring-label {
            position: absolute; font-size: 0.72rem; font-weight: 800; color: var(--text);
        }
        .weather-tile {
            flex: 1; min-width: 140px; padding: 11px 13px; border-radius: 18px;
            background: var(--row-bg); border: 1px solid var(--card-border);
        }
        .theme-swatch-card {
            display: flex; align-items: center; justify-content: space-between; gap: 10px;
            padding: 10px 14px; border-radius: 20px; border: 1.5px solid var(--card-border);
            background: var(--row-bg); cursor: pointer; text-align: left; width: 100%;
            transition: transform .15s ease, border-color .2s ease;
        }
        .theme-swatch-card.active {
            border-color: var(--accent); background: var(--accent-soft);
        }
        .theme-swatch-card:active { transform: scale(0.97); }
        .theme-dots { display: inline-flex; gap: 4px; }
        .theme-dot { width: 14px; height: 14px; border-radius: 50%; display: inline-block; border: 1px solid rgba(255,255,255,0.7); }
        .hub-grid {
            display: grid; grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); gap: 10px;
        }
        .hub-tile {
            display: flex; flex-direction: column; align-items: flex-start; gap: 6px;
            padding: 13px; border-radius: 22px; border: 1px solid var(--card-border);
            background: var(--row-bg); color: var(--text); cursor: pointer; text-align: left;
            transition: transform .16s cubic-bezier(.22,1,.36,1), background .2s ease;
        }
        .hub-tile:hover { background: var(--accent-soft); }
        .hub-tile:active { transform: scale(0.95); }
        .modal-header-band {
            display: flex; align-items: center; justify-content: space-between; gap: 10px;
            padding: 14px 18px; margin: -20px -20px 14px -20px;
            background: linear-gradient(125deg, var(--accent-soft), rgba(236,72,153,0.12));
            border-bottom: 1px solid var(--card-border);
        }
        .badge-count { background: var(--accent-soft); color: var(--accent); padding: 4px 10px; border-radius: 999px; font-size: 0.78rem; font-weight: 800; white-space:nowrap; }
        .chips { display: flex; flex-wrap: wrap; gap: 7px; margin-top: 8px; }
        .chip { display: inline-flex; align-items: center; gap: 5px; background: var(--accent-soft); color: var(--text); padding: 5px 11px; border-radius: 999px; font-size: 0.82rem; font-weight: 700; }
        .glass-row { display: flex; align-items: center; gap: 10px; background: var(--row-bg); padding: 10px 13px; border-radius: 18px; margin-bottom: 8px; border: 1px solid var(--card-border); flex-wrap: wrap; }
        .time-pill { background: linear-gradient(135deg, var(--accent), var(--accent-2)); color: #fff; padding: 4px 10px; border-radius: 999px; font-size: 0.78rem; font-weight: 800; white-space: nowrap; }
        .row-body { flex: 1; min-width: 140px; }
        .row-title { font-weight: 700; word-break: break-word; display:flex; align-items:center; gap:6px; flex-wrap:wrap; }
        .row-title.done { text-decoration: line-through; opacity: 0.55; }
        .row-note { font-size: 0.82rem; color: var(--muted); margin-top: 2px; word-break: break-word; }
        .del-btn { color: #ef4444; text-decoration: none; font-size: 0.78rem; font-weight: 800; padding: 5px 9px; border-radius: 10px; background: rgba(239,68,68,0.12); white-space: nowrap; border:none; cursor:pointer; }
        .toggle-btn { text-decoration: none; display: inline-flex; align-items: center; }
        .add-form { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; align-items: center; }
        .inline-edit { background: var(--row-bg); padding: 10px; border-radius: 16px; border: 1px solid var(--card-border); margin-top: 6px; }
        .add-form input, .add-form textarea, .add-form select, .select-input, .text-input {
            flex: 1; min-width: 110px; padding: 9px 12px; border-radius: 14px;
            border: 1px solid var(--input-border); background: var(--input-bg); color: var(--text); font-size: 0.88rem; font-family: inherit;
        }
        .select-input { flex: 0 0 auto; min-width: 96px; }
        .add-form button[type="submit"] {
            padding: 9px 16px; border-radius: 14px; border: none;
            background: linear-gradient(135deg, var(--accent), var(--accent-2));
            color: #fff; font-weight: 800; cursor: pointer;
        }
        .bath-grid { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 6px; }
        .bath-pill { display: inline-flex; align-items: center; gap: 6px; background: var(--accent-soft); padding: 5px 10px; border-radius: 999px; font-size: 0.82rem; }
        .step-btn { text-decoration: none; font-weight: 800; font-size: 0.8rem; padding: 3px 9px; border-radius: 999px; background: rgba(239,68,68,0.14); color: #ef4444; border:none; cursor:pointer; }
        .step-plus { background: rgba(16,185,129,0.16); color: #059669; }
        .progress-track { height: 10px; border-radius: 999px; background: var(--accent-soft); overflow: hidden; margin: 8px 0; }
        .progress-fill { height: 100%; border-radius: 999px; background: linear-gradient(90deg, var(--accent), var(--accent-2)); transition: width .35s ease; }
        .sticky-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(170px, 1fr)); gap: 10px; margin-top: 10px; }
        .sticky-card { padding: 12px; border-radius: 18px; color: #0f172a; box-shadow: 0 6px 14px rgba(0,0,0,0.08); }
        .sticky-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
        .chat-feed { max-height: 300px; overflow-y: auto; display: flex; flex-direction: column; gap: 8px; }
        .chat-bubble { background: var(--row-bg); padding: 10px 13px; border-radius: 16px; display: flex; flex-direction: column; gap: 3px; border: 1px solid var(--card-border); }
        .chat-bubble strong { font-size: 0.8rem; color: var(--accent); }
        .seat-grid { display: flex; flex-direction: column; gap: 8px; margin-top: 10px; }
        .seat-row { display: grid; grid-template-columns: repeat(3, 1fr) 28px repeat(2, 1fr); gap: 6px; align-items: center; }
        .seat-btn {
            padding: 8px 4px; border-radius: 12px; border: 1px solid var(--card-border);
            background: var(--row-bg); color: var(--text); font-weight: 800; font-size: 0.78rem;
            cursor: pointer; text-align: center; min-height: 44px; display:flex; flex-direction:column; align-items:center; justify-content:center;
        }
        .seat-btn.occupied {
            background: linear-gradient(135deg, var(--accent), var(--accent-2));
            color: #fff; border-color: transparent;
        }
        .aisle-mark { text-align: center; font-size: 0.72rem; color: var(--muted); font-weight: 800; }
        .bingo-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-top: 10px; }
        .bingo-cell {
            padding: 12px 8px; border-radius: 18px; border: 1.5px solid var(--card-border);
            background: var(--row-bg); color: var(--text); text-align: center; cursor: pointer;
            display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 5px;
            min-height: 92px; text-decoration: none;
        }
        .bingo-cell.done {
            background: linear-gradient(135deg, rgba(16,185,129,0.22), rgba(79,70,229,0.22));
            border-color: #10b981;
        }
        .photo-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(140px, 1fr)); gap: 10px; margin-top: 10px; }
        .photo-card { position: relative; border-radius: 18px; overflow: hidden; border: 1px solid var(--card-border); background: var(--row-bg); }
        .photo-card img { width: 100%; height: 130px; object-fit: cover; display: block; cursor: pointer; }
        .photo-card .photo-del { position: absolute; top: 6px; right: 6px; background: rgba(15,23,42,0.72); color:#fff; border:none; border-radius:999px; padding:4px 8px; font-size:0.72rem; cursor:pointer; }
        .blueprint-grid, .cards-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 12px; margin-top: 10px; }
        .sub-card { background: var(--row-bg); border: 1px solid var(--card-border); border-radius: 20px; padding: 14px; display: flex; flex-direction: column; gap: 8px; }
        .canvas-box { width: 100%; border-radius: 20px; overflow: hidden; background: #0b1120; border: 1px solid var(--card-border); }
        canvas.interactive-canvas { width: 100%; height: auto; display: block; touch-action: none; }
        .dpad { display: grid; grid-template-columns: repeat(3, 52px); gap: 6px; justify-content: center; margin: 10px auto; }
        .dpad button { height: 46px; border-radius: 14px; border: 1px solid var(--card-border); background: var(--accent-soft); color: var(--text); font-weight: 800; cursor: pointer; }
        .modal-backdrop {
            display: none; position: fixed; inset: 0; z-index: 80;
            background: rgba(2, 6, 23, 0.65); backdrop-filter: blur(8px);
            align-items: center; justify-content: center; padding: 16px;
        }
        .modal-backdrop.open { display: flex; }
        .modal-card {
            width: 100%; max-width: 580px; max-height: 90vh; overflow-y: auto; overflow-x: hidden;
            background: var(--card-strong); border: 1.5px solid var(--card-border);
            border-radius: 32px; padding: 20px; box-shadow: var(--shadow), inset 0 1px 0 var(--specular-top);
            animation: dialogPopIn .24s cubic-bezier(.22,1,.36,1);
        }
        .settlement-box { margin-top: 10px; padding: 12px; border-radius: 18px; background: var(--row-bg); border: 1px solid var(--card-border); }
        .settle-table { width: 100%; border-collapse: collapse; font-size: 0.88rem; }
        .settle-table td { padding: 5px 6px; }
        .settle-table .amt { text-align: right; font-weight: 800; color: #10b981; }
        .day-heading { margin: 12px 0 6px 0; color: var(--accent); font-size: 0.96rem; display:flex; align-items:center; gap:6px; }
        .empty { color: var(--muted); font-size: 0.88rem; }
        .urgent-red { border-left: 5px solid #ef4444; }
        .urgent-amber { border-left: 5px solid #f59e0b; }
        .urgent-green { border-left: 5px solid #10b981; }
        #toast {
            position: fixed; bottom: 76px; left: 50%; transform: translateX(-50%) translateY(16px);
            background: #0f172a; color: #fff; padding: 10px 18px; border-radius: 999px;
            font-size: 0.84rem; font-weight: 700; opacity: 0; pointer-events: none;
            transition: opacity .22s ease, transform .22s ease; z-index: 100;
            box-shadow: 0 10px 25px rgba(0,0,0,0.3);
        }
        #toast.show { opacity: 1; transform: translateX(-50%) translateY(0); }
        .shiori-studio-modal { max-width: 960px !important; }
        .shiori-studio-frame {
            width: 100%; height: 420px; border: 1.5px solid var(--card-border);
            border-radius: 18px; background: #ffffff; display: block;
            box-shadow: 0 8px 24px rgba(15, 23, 42, 0.10);
        }
        .shiori-code-area {
            width: 100%; min-height: 220px; padding: 12px; border-radius: 16px;
            border: 1px solid var(--input-border); background: #0f172a; color: #e2e8f0;
            font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
            font-size: 0.78rem; line-height: 1.5; resize: vertical;
        }
        .shiori-preset-grid {
            display: grid; grid-template-columns: repeat(auto-fill, minmax(170px, 1fr)); gap: 8px;
        }
        /* v5.0 Trip Health, Budget Breakdown Bar, Timeline Spine & Command Palette */
        .health-grade-pill {
            display: inline-flex; align-items: center; gap: 4px;
            padding: 3px 9px; border-radius: 999px; font-size: 0.72rem; font-weight: 900;
            background: linear-gradient(135deg, var(--accent), var(--accent-2)); color: #fff;
            white-space: nowrap; flex-shrink: 0;
        }
        .health-alert-list { display: flex; flex-direction: column; gap: 7px; margin-top: 10px; }
        .health-alert-row {
            display: flex; align-items: center; justify-content: space-between; gap: 10px;
            width: 100%; text-align: left; cursor: pointer;
            padding: 9px 12px; border-radius: 16px;
            border: 1px solid var(--card-border); background: var(--row-bg); color: var(--text);
            transition: transform .16s ease, background .18s ease;
        }
        .health-alert-row:hover { background: var(--accent-soft); }
        .health-alert-row:active { transform: scale(0.985); }
        .health-alert-row.sev-action { border-left: 4px solid var(--danger); }
        .health-alert-row.sev-warn { border-left: 4px solid var(--warning); }
        .health-alert-row.sev-info { border-left: 4px solid var(--accent); }
        .budget-stack-bar {
            display: flex; width: 100%; height: 14px; border-radius: 999px;
            overflow: hidden; background: var(--accent-soft); gap: 2px; margin: 10px 0 8px 0;
            border: 1px solid var(--card-border);
        }
        .budget-seg { height: 100%; transition: width .35s ease; min-width: 4px; }
        .budget-legend { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 10px; }
        .budget-legend-item {
            display: inline-flex; align-items: center; gap: 5px;
            font-size: 0.78rem; font-weight: 700; color: var(--text);
        }
        .budget-swatch { width: 9px; height: 9px; border-radius: 50%; display: inline-block; flex-shrink: 0; }
        .tl-spine-wrap { display: flex; align-items: stretch; gap: 10px; margin-bottom: 8px; }
        .tl-spine-col {
            width: 18px; display: flex; flex-direction: column; align-items: center; flex-shrink: 0; padding-top: 14px;
        }
        .tl-spine-node {
            width: 12px; height: 12px; border-radius: 50%;
            background: linear-gradient(135deg, var(--accent), var(--accent-2));
            border: 2px solid var(--card-strong); box-shadow: 0 0 0 2px var(--accent-soft); flex-shrink: 0;
        }
        .tl-spine-node.conflict {
            background: var(--danger); box-shadow: 0 0 0 3px rgba(239, 68, 68, 0.28);
        }
        .tl-spine-line {
            width: 2px; flex: 1; margin-top: 4px; border-radius: 999px;
            background: linear-gradient(180deg, var(--accent-soft), transparent);
        }
        .tl-spine-card { flex: 1; min-width: 0; }
        .conflict-pill {
            display: inline-flex; align-items: center; gap: 4px;
            padding: 3px 8px; border-radius: 999px; font-size: 0.72rem; font-weight: 800;
            background: rgba(239, 68, 68, 0.14); color: var(--danger);
        }
        .cmd-palette-list {
            display: flex; flex-direction: column; gap: 6px; max-height: 52vh; overflow-y: auto; margin-top: 10px;
        }
        .cmd-hit-row {
            display: flex; align-items: center; gap: 10px; width: 100%; text-align: left;
            padding: 10px 12px; border-radius: 16px; border: 1px solid var(--card-border);
            background: var(--row-bg); color: var(--text); cursor: pointer;
            transition: background .16s ease, transform .14s ease;
        }
        .cmd-hit-row:hover { background: var(--accent-soft); }
        .cmd-hit-row:active { transform: scale(0.985); }
        @media print {
            body { background: #fff !important; animation: none !important; color: #000 !important; padding: 0; }
            .topbar, .nav-rail, .bottom-dock, .subtab-bar, .add-form, .del-btn, .tools-row, .plan-switcher, .step-btn { display: none !important; }
            .tab-pane, .subtab-panel { display: block !important; margin-bottom: 16px; }
            .hero, .glass-card { box-shadow: none !important; border: 1px solid #cbd5e1 !important; backdrop-filter: none !important; break-inside: avoid; }
        }
        """.trimIndent()
    }

    private data class ThemePaletteCss(
        val lightMesh: String,
        val darkMesh: String,
        val accent1: String,
        val accent2: String,
        val accent3: String
    )
}
