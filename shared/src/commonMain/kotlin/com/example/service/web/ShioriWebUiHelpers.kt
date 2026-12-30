package com.example.service.web

import com.example.core.designsystem.CustomGlyphId
import com.example.core.designsystem.CustomGlyphs
import com.example.core.platform.formatDecimal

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
                "printer", "book_open", "code_spark", "compass_rose", "check_shield",
                "apps", "expand", "menu", "menu_open", "globe", "refresh", "warn"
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

    /** A field with its name above: a number alone says nothing. */
    fun field(label: String, input: String): String = """<label class="field"><span>${esc(label)}</span>$input</label>"""

    /** A sticker is kept as the name of its picture and a word: "travel_onsen 温泉". Only the word is for people. */
    fun stickerWord(sticker: String): String =
        if (Regex("^[a-z][a-z0-9_]*( .*)?$").matches(sticker)) sticker.substringAfter(' ', "") else sticker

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
                    stroke-dasharray="$circumference" stroke-dashoffset="${offset.formatDecimal(2)}"
                    transform="rotate(-90 26 26)" style="transition:stroke-dashoffset .55s cubic-bezier(.22,1,.36,1);"/>
            </svg>
            <span class="wave-ring-label">${clamped}%</span>
        </div>
        """.trimIndent()
    }
}
