package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.core.platform.platformCurrentTimeMillis
import com.example.data.models.ChecklistItem
import com.example.data.models.FoodPlan
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

enum class TripModePreset(
    val code: String,
    val labelJa: String,
    val subtitleJa: String,
    val glyph: String,
    val dndMode: String
) {
    OFF(
        code = "OFF",
        labelJa = "通常（復元）",
        subtitleJa = "旅行前のスマホ設定へ安全に復元します",
        glyph = "check_green",
        dndMode = "off"
    ),
    OUTDOOR_ACTIVE(
        code = "OUTDOOR_ACTIVE",
        labelJa = "屋外満喫",
        subtitleJa = "旅行カラー・ライト表示・明るさUP・画面消灯5分・重要通知のみ",
        glyph = "sun",
        dndMode = "priority"
    ),
    TRANSIT_BALANCED(
        code = "TRANSIT_BALANCED",
        labelJa = "移動バランス",
        subtitleJa = "旅行カラー・標準輝度・画面消灯2分・重要通知のみ",
        glyph = "travel_train",
        dndMode = "priority"
    ),
    BATTERY_SAVER(
        code = "BATTERY_SAVER",
        labelJa = "電池温存",
        subtitleJa = "旅行カラー・ダーク表示・省電力ON・明るさ控えめ・画面消灯30秒",
        glyph = "bolt",
        dndMode = "priority"
    ),
    UI_ONLY(
        code = "UI_ONLY",
        labelJa = "見た目だけ",
        subtitleJa = "色・文字サイズだけ旅行仕様に。明るさ・通知・電池・位置情報は変更しません",
        glyph = "sparkles",
        dndMode = ""
    ),
    NIGHT_REST(
        code = "NIGHT_REST",
        labelJa = "夜・宿",
        subtitleJa = "旅行カラー・ダーク表示・明るさ自動・画面消灯1分・重要通知のみ",
        glyph = "travel_onsen",
        dndMode = "priority"
    );

    companion object {
        fun fromCode(raw: String): TripModePreset =
            entries.firstOrNull { it.code.equals(raw.trim(), ignoreCase = true) } ?: OFF
    }
}

@Serializable
data class SystemSettingSpec(
    val namespace: String,
    val key: String,
    val value: String
) {
    fun encode(): String = "$namespace:$key=$value"
}

@Serializable
data class SystemTripSnapshot(
    val screenOffTimeoutMs: String? = null,
    val screenBrightness: String? = null,
    val screenBrightnessMode: String? = null,
    val windowAnimScale: String? = null,
    val transitionAnimScale: String? = null,
    val animatorDurationScale: String? = null,
    val lowPower: String? = null,
    val locationMode: String? = null,
    val dndMode: String? = null,
    val capturedAtMs: Long = 0L,
    val fontScale: String? = null,
    val nightMode: String? = null,
    val themeOverlayJson: String? = null,
    /** False for snapshots saved before phone UI settings were tracked: their originals are unknown. */
    val uiCaptured: Boolean = false,
    /** True while only the phone UI differs from the originals, so only the UI may be restored. */
    val uiOnly: Boolean = false
) {
    fun hasAnySetting(): Boolean = listOf(
        screenOffTimeoutMs,
        screenBrightness,
        screenBrightnessMode,
        windowAnimScale,
        transitionAnimScale,
        animatorDurationScale,
        lowPower,
        locationMode,
        dndMode
    ).any { !it.isNullOrBlank() && !it.equals("null", ignoreCase = true) }
}

@Immutable
data class SystemTripStatusUi(
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val screenOffTimeoutMs: Int = -1,
    val screenBrightness: Int = -1,
    val screenBrightnessMode: Int = -1,
    val windowAnimScale: String = "",
    val lowPower: Boolean = false,
    val dndMode: String = "unknown",
    val locationMode: Int = -1,
    val freeStorageMb: Long = -1L,
    val shizukuUid: Int = -1,
    val updatedAtMs: Long = 0L
)

@Immutable
data class TightBufferAlert(
    val day: Int,
    val fromItemId: Int,
    val toItemId: Int,
    val fromLabel: String,
    val toLabel: String,
    val fromTimeMinutes: Int,
    val gapMinutes: Int
)

enum class AuditSeverity {
    OK,
    WARN,
    FIXABLE
}

@Immutable
data class PreTripAuditIssue(
    val id: String,
    val severity: AuditSeverity,
    val title: String,
    val detail: String
)

@Immutable
data class PreTripAuditReport(
    val badge: String = "READY",
    val score: Int = 100,
    val legacySortOrderCount: Int = 0,
    val duplicateTimelineCount: Int = 0,
    val tightBufferAlerts: List<TightBufferAlert> = emptyList(),
    val unreservedMealCount: Int = 0,
    val checklistDone: Int = 0,
    val checklistTotal: Int = 0,
    val issues: List<PreTripAuditIssue> = emptyList(),
    val checkedAtMs: Long = 0L
) {
    val hasAutoRepairableIssues: Boolean
        get() = legacySortOrderCount > 0 || duplicateTimelineCount > 0
}

object TripModeEngine {

    private val jsonCodec = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    const val THEME_OVERLAY_KEY = "theme_customization_overlay_packages"

    /** Value meaning "this setting did not exist": the key is deleted instead of written. */
    const val UNSET_VALUE = "__unset__"

    private const val MAX_THEME_JSON_CHARS = 2048
    private val ALLOWED_NIGHT_MODES = setOf("yes", "no", "auto", "custom_schedule", "custom_bedtime")
    private val UI_KEYS = setOf("font_scale", "night", THEME_OVERLAY_KEY)

    val ALLOWED_DND_MODES: Set<String> = setOf("off", "priority", "alarms", "none")

    private val ALLOWED_SYSTEM_KEYS: Set<String> = setOf(
        "screen_off_timeout",
        "screen_brightness",
        "screen_brightness_mode",
        "font_scale"
    )
    private val ALLOWED_GLOBAL_KEYS: Set<String> = setOf(
        "window_animation_scale",
        "transition_animation_scale",
        "animator_duration_scale",
        "low_power"
    )
    private val ALLOWED_SECURE_KEYS: Set<String> = setOf(
        "location_mode",
        THEME_OVERLAY_KEY
    )

    /**
     * Strict allowlist & numeric bounds validation shared between the privileged Shizuku
     * UserService and unit tests. Zero arbitrary shell input is permitted.
     */
    fun validateSystemSetting(namespace: String, key: String, value: String): Boolean {
        val ns = namespace.trim().lowercase()
        val k = key.trim().lowercase()
        val v = value.trim()
        if (v.isEmpty() || v.equals("null", ignoreCase = true)) return false

        val allowed = when (ns) {
            "system" -> k in ALLOWED_SYSTEM_KEYS
            "global" -> k in ALLOWED_GLOBAL_KEYS
            "secure" -> k in ALLOWED_SECURE_KEYS
            "uimode" -> k == "night"
            else -> false
        }
        if (!allowed) return false

        return when (k) {
            "screen_off_timeout" -> v.toIntOrNull()?.let { it in 15_000..1_800_000 } == true
            "screen_brightness" -> v.toIntOrNull()?.let { it in 1..255 } == true
            "screen_brightness_mode" -> v == "0" || v == "1"
            "low_power" -> v == "0" || v == "1"
            "font_scale" -> v.toFloatOrNull()?.let { it in 0.5f..2.5f } == true
            "night" -> v in ALLOWED_NIGHT_MODES
            THEME_OVERLAY_KEY -> v == UNSET_VALUE || isSafeThemeOverlayJson(v)
            "location_mode" -> v.toIntOrNull()?.let { it in 0..3 } == true
            "window_animation_scale",
            "transition_animation_scale",
            "animator_duration_scale" -> v.toFloatOrNull()?.let { !it.isNaN() && !it.isInfinite() && it in 0.0f..2.0f } == true
            else -> false
        }
    }

    private fun isSafeThemeOverlayJson(value: String): Boolean =
        value.length <= MAX_THEME_JSON_CHARS &&
            value.none { it == '|' || it.isISOControl() } &&
            runCatching { jsonCodec.parseToJsonElement(value) is JsonObject }.getOrDefault(false)

    fun validateDndMode(mode: String): Boolean =
        mode.trim().lowercase() in ALLOWED_DND_MODES

    fun parseSettingSpec(encoded: String): SystemSettingSpec? {
        val colonIdx = encoded.indexOf(':')
        val eqIdx = encoded.indexOf('=')
        if (colonIdx <= 0 || eqIdx <= colonIdx + 1 || eqIdx >= encoded.lastIndex) return null
        val ns = encoded.substring(0, colonIdx).trim().lowercase()
        val key = encoded.substring(colonIdx + 1, eqIdx).trim().lowercase()
        val value = encoded.substring(eqIdx + 1).trim()
        if (!validateSystemSetting(ns, key, value)) return null
        return SystemSettingSpec(ns, key, value)
    }

    /** Phone-wide look of a preset. Never shrinks text the user already made larger. */
    fun buildPhoneUiCommands(
        preset: TripModePreset,
        original: SystemTripSnapshot,
        look: TripLook = TripLook()
    ): List<SystemSettingSpec> {
        if (preset == TripModePreset.OFF || !original.uiCaptured) return emptyList()
        val currentScale = original.fontScale?.toFloatOrNull() ?: 1f
        val night = look.isDark(preset)?.let { if (it) "yes" else "no" }
        val textScale = look.textSize.phoneScale
        return buildList {
            look.color.accentHex?.let {
                add(SystemSettingSpec("secure", THEME_OVERLAY_KEY, travelThemeOverlayJson(original.themeOverlayJson, it)))
            }
            if (textScale != null && currentScale < textScale) {
                add(SystemSettingSpec("system", "font_scale", textScale.toString()))
            }
            // Without a known original the night mode could not be restored, so leave it alone.
            if (night != null && original.nightMode != null) add(SystemSettingSpec("uimode", "night", night))
        }.filter { validateSystemSetting(it.namespace, it.key, it.value) }
    }

    private fun travelThemeOverlayJson(originalJson: String?, accentHex: String): String {
        val base = originalJson
            ?.let { runCatching { jsonCodec.parseToJsonElement(it) as? JsonObject }.getOrNull() }
            .orEmpty()
        return JsonObject(
            base + mapOf(
                "android.theme.customization.system_palette" to JsonPrimitive(accentHex),
                "android.theme.customization.accent_color" to JsonPrimitive(accentHex),
                "android.theme.customization.color_source" to JsonPrimitive("preset"),
                "android.theme.customization.theme_style" to JsonPrimitive("VIBRANT")
            )
        ).toString()
    }

    /** Picks the originals to restore later, without ever recording trip-mode values as originals. */
    fun resolveOriginalSnapshot(
        existing: SystemTripSnapshot?,
        fresh: SystemTripSnapshot?,
        preset: TripModePreset
    ): SystemTripSnapshot? = when {
        existing == null -> fresh?.copy(uiOnly = preset == TripModePreset.UI_ONLY)
        fresh == null -> existing
        existing.uiOnly -> fresh.copy(
            fontScale = existing.fontScale,
            nightMode = existing.nightMode,
            themeOverlayJson = existing.themeOverlayJson,
            uiCaptured = existing.uiCaptured,
            uiOnly = preset == TripModePreset.UI_ONLY
        )
        !existing.uiCaptured -> existing.copy(
            fontScale = fresh.fontScale,
            nightMode = fresh.nightMode,
            themeOverlayJson = fresh.themeOverlayJson,
            uiCaptured = fresh.uiCaptured
        )
        else -> existing
    }

    /**
     * Commands for [preset]. When [switching] from another preset, everything the new preset does
     * not set goes back to its original value, so nothing leaks from the previous preset.
     */
    fun buildActivationCommands(
        preset: TripModePreset,
        original: SystemTripSnapshot,
        switching: Boolean,
        look: TripLook = TripLook()
    ): List<SystemSettingSpec> {
        val merged = LinkedHashMap<String, SystemSettingSpec>()
        if (switching) buildRestoreCommands(original).forEach { merged[it.key] = it }
        (buildPresetCommands(preset) + buildPhoneUiCommands(preset, original, look)).forEach { merged[it.key] = it }
        return merged.values.toList()
    }

    fun buildPresetCommands(preset: TripModePreset): List<SystemSettingSpec> = when (preset) {
        TripModePreset.OFF, TripModePreset.UI_ONLY -> emptyList()
        TripModePreset.OUTDOOR_ACTIVE -> listOf(
            SystemSettingSpec("system", "screen_off_timeout", "300000"),
            SystemSettingSpec("system", "screen_brightness_mode", "0"),
            SystemSettingSpec("system", "screen_brightness", "215"),
            SystemSettingSpec("global", "window_animation_scale", "0.5"),
            SystemSettingSpec("global", "transition_animation_scale", "0.5"),
            SystemSettingSpec("global", "animator_duration_scale", "0.5"),
            SystemSettingSpec("global", "low_power", "0"),
            SystemSettingSpec("secure", "location_mode", "3")
        )
        TripModePreset.TRANSIT_BALANCED -> listOf(
            SystemSettingSpec("system", "screen_off_timeout", "120000"),
            SystemSettingSpec("system", "screen_brightness_mode", "1"),
            SystemSettingSpec("global", "window_animation_scale", "0.5"),
            SystemSettingSpec("global", "transition_animation_scale", "0.5"),
            SystemSettingSpec("global", "animator_duration_scale", "0.5"),
            SystemSettingSpec("global", "low_power", "0"),
            SystemSettingSpec("secure", "location_mode", "3")
        )
        TripModePreset.BATTERY_SAVER -> listOf(
            SystemSettingSpec("system", "screen_off_timeout", "30000"),
            SystemSettingSpec("system", "screen_brightness_mode", "0"),
            SystemSettingSpec("system", "screen_brightness", "70"),
            SystemSettingSpec("global", "window_animation_scale", "0.0"),
            SystemSettingSpec("global", "transition_animation_scale", "0.0"),
            SystemSettingSpec("global", "animator_duration_scale", "0.0"),
            SystemSettingSpec("global", "low_power", "1")
        )
        TripModePreset.NIGHT_REST -> listOf(
            SystemSettingSpec("system", "screen_off_timeout", "60000"),
            SystemSettingSpec("system", "screen_brightness_mode", "1"),
            SystemSettingSpec("global", "low_power", "0")
        )
    }

    fun buildRestoreCommands(snapshot: SystemTripSnapshot): List<SystemSettingSpec> {
        val candidates = listOfNotNull(
            snapshot.screenOffTimeoutMs?.let { SystemSettingSpec("system", "screen_off_timeout", it) },
            snapshot.screenBrightnessMode?.let { SystemSettingSpec("system", "screen_brightness_mode", it) },
            snapshot.screenBrightness?.let { SystemSettingSpec("system", "screen_brightness", it) },
            snapshot.windowAnimScale?.let { SystemSettingSpec("global", "window_animation_scale", it) },
            snapshot.transitionAnimScale?.let { SystemSettingSpec("global", "transition_animation_scale", it) },
            snapshot.animatorDurationScale?.let { SystemSettingSpec("global", "animator_duration_scale", it) },
            snapshot.lowPower?.let { SystemSettingSpec("global", "low_power", it) },
            snapshot.locationMode?.let { SystemSettingSpec("secure", "location_mode", it) }
        ) + if (snapshot.uiCaptured) {
            listOfNotNull(
                SystemSettingSpec("system", "font_scale", snapshot.fontScale ?: "1.0"),
                SystemSettingSpec("secure", THEME_OVERLAY_KEY, snapshot.themeOverlayJson ?: UNSET_VALUE),
                snapshot.nightMode?.let { SystemSettingSpec("uimode", "night", it) }
            )
        } else {
            emptyList()
        }
        return candidates.filter {
            (!snapshot.uiOnly || it.key in UI_KEYS) && validateSystemSetting(it.namespace, it.key, it.value)
        }
    }

    fun resolveRestoreDndMode(snapshot: SystemTripSnapshot): String {
        val candidate = snapshot.dndMode?.trim()?.lowercase().orEmpty()
        return if (candidate in ALLOWED_DND_MODES) candidate else "off"
    }

    fun encodeSnapshotJson(snapshot: SystemTripSnapshot): String =
        runCatching { jsonCodec.encodeToString(snapshot) }.getOrDefault("")

    fun decodeSnapshotJson(raw: String): SystemTripSnapshot? {
        if (raw.isBlank()) return null
        return runCatching { jsonCodec.decodeFromString<SystemTripSnapshot>(raw) }.getOrNull()
    }

    fun parseSnapshotPayload(raw: String, capturedAtMs: Long = platformCurrentTimeMillis()): SystemTripSnapshot? {
        if (!raw.startsWith("OK:")) return null
        val map = parsePipeMap(raw.removePrefix("OK:"))
        fun clean(k: String): String? =
            map[k]?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

        val snap = SystemTripSnapshot(
            screenOffTimeoutMs = clean("screen_off_timeout"),
            screenBrightness = clean("screen_brightness"),
            screenBrightnessMode = clean("screen_brightness_mode"),
            windowAnimScale = clean("window_animation_scale"),
            transitionAnimScale = clean("transition_animation_scale"),
            animatorDurationScale = clean("animator_duration_scale"),
            lowPower = clean("low_power"),
            locationMode = clean("location_mode"),
            dndMode = normalizeDndFromZenMode(clean("zen_mode")),
            capturedAtMs = capturedAtMs,
            fontScale = clean("font_scale"),
            nightMode = clean("night")?.lowercase()?.takeIf { it in ALLOWED_NIGHT_MODES },
            themeOverlayJson = clean(THEME_OVERLAY_KEY),
            // A theme that could not be written back must not be replaced.
            uiCaptured = map["ui_captured"] == "1" &&
                clean(THEME_OVERLAY_KEY).let { it == null || isSafeThemeOverlayJson(it) }
        )
        return snap.takeIf { it.hasAnySetting() }
    }

    fun parseStatusPayload(raw: String, updatedAtMs: Long = platformCurrentTimeMillis()): SystemTripStatusUi? {
        if (!raw.startsWith("OK:")) return null
        val map = parsePipeMap(raw.removePrefix("OK:"))
        return SystemTripStatusUi(
            batteryPercent = map["battery_pct"]?.toIntOrNull()?.coerceIn(-1, 100) ?: -1,
            isCharging = map["charging"]?.toBooleanStrictOrNull() ?: false,
            screenOffTimeoutMs = map["screen_off_timeout"]?.toIntOrNull() ?: -1,
            screenBrightness = map["screen_brightness"]?.toIntOrNull() ?: -1,
            screenBrightnessMode = map["screen_brightness_mode"]?.toIntOrNull() ?: -1,
            windowAnimScale = map["window_animation_scale"].orEmpty().takeUnless { it == "null" }.orEmpty(),
            lowPower = map["low_power"] == "1",
            dndMode = normalizeDndFromZenMode(map["zen_mode"]) ?: "unknown",
            locationMode = map["location_mode"]?.toIntOrNull() ?: -1,
            freeStorageMb = map["free_mb"]?.toLongOrNull() ?: -1L,
            shizukuUid = map["uid"]?.toIntOrNull() ?: -1,
            updatedAtMs = updatedAtMs
        )
    }

    fun normalizeDndFromZenMode(rawZen: String?): String? {
        return when (rawZen?.trim()?.lowercase()) {
            "0", "off" -> "off"
            "1", "priority" -> "priority"
            "2", "none", "total_silence" -> "none"
            "3", "alarms" -> "alarms"
            else -> null
        }
    }

    private fun parsePipeMap(body: String): Map<String, String> =
        body.split('|')
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null else part.substring(0, idx).trim() to part.substring(idx + 1).trim()
            }
            .toMap()

    /**
     * Experimental departure buffer radar: detects consecutive same-day stops with < 20 min gap
     * so families can tap +15m / +30m shift before falling behind schedule.
     */
    fun findTightBuffers(
        timeline: List<TimelineItem>,
        minComfortableGapMinutes: Int = 20
    ): List<TightBufferAlert> {
        if (timeline.size < 2) return emptyList()
        val alerts = mutableListOf<TightBufferAlert>()
        val sorted = TripAnalyticsEngine.sortTimelineForDisplay(timeline)
        sorted.groupBy { it.day }.forEach { (day, dayItems) ->
            val timed = dayItems.mapNotNull { item ->
                TripAnalyticsEngine.parseTimeMinutes(item.time)?.let { mins -> item to mins }
            }
            for (i in 0 until timed.lastIndex) {
                val (curr, currMins) = timed[i]
                val (next, nextMins) = timed[i + 1]
                val gap = nextMins - currMins
                if (gap in 0 until minComfortableGapMinutes) {
                    alerts.add(
                        TightBufferAlert(
                            day = day,
                            fromItemId = curr.id,
                            toItemId = next.id,
                            fromLabel = "${curr.time} ${curr.activity}".trim(),
                            toLabel = "${next.time} ${next.activity}".trim(),
                            fromTimeMinutes = nextMins,
                            gapMinutes = gap
                        )
                    )
                }
            }
        }
        return alerts
    }

    fun countDuplicateTimelineItems(timeline: List<TimelineItem>): Int {
        if (timeline.size < 2) return 0
        val seen = HashSet<String>()
        var dups = 0
        timeline.forEach { item ->
            val key = "${item.day}|${item.time.trim()}|${item.activity.trim().lowercase()}"
            if (!seen.add(key)) dups++
        }
        return dups
    }

    fun runPreTripReadinessAudit(
        plan: TravelPlan?,
        timeline: List<TimelineItem>,
        checklist: List<ChecklistItem>,
        foodPlans: List<FoodPlan>,
        nowMs: Long = platformCurrentTimeMillis()
    ): PreTripAuditReport {
        if (plan == null) {
            return PreTripAuditReport(
                badge = "CHECK",
                score = 20,
                issues = listOf(
                    PreTripAuditIssue(
                        id = "no_plan",
                        severity = AuditSeverity.WARN,
                        title = "旅行プランが未選択です",
                        detail = "出発前にメインの旅行プランを選択または作成してください"
                    )
                ),
                checkedAtMs = nowMs
            )
        }

        val issues = mutableListOf<PreTripAuditIssue>()
        var score = 100

        if (plan.startDateString.isBlank()) {
            score -= 10
            issues.add(
                PreTripAuditIssue(
                    id = "missing_date",
                    severity = AuditSeverity.WARN,
                    title = "出発日が未設定です",
                    detail = "カウントダウンと当日ガイドの精度を高めるため日付を設定してください"
                )
            )
        }
        if (plan.accommodation.isBlank() || plan.accommodation == "未定") {
            score -= 8
            issues.add(
                PreTripAuditIssue(
                    id = "missing_accom",
                    severity = AuditSeverity.WARN,
                    title = "宿泊先が未登録です",
                    detail = "オフライン時の確認用に宿泊先名やメモを入れておくと安心です"
                )
            )
        }

        val legacyOrderCount = timeline.count { it.sortOrder <= 0 }
        if (legacyOrderCount > 0) {
            score -= 12
            issues.add(
                PreTripAuditIssue(
                    id = "legacy_sort",
                    severity = AuditSeverity.FIXABLE,
                    title = "旧形式の並び順が ${legacyOrderCount} 件あります",
                    detail = "「自動修復」で最新の1始まりsortOrderに安全に整列できます"
                )
            )
        }

        val dupCount = countDuplicateTimelineItems(timeline)
        if (dupCount > 0) {
            score -= 12
            issues.add(
                PreTripAuditIssue(
                    id = "dup_timeline",
                    severity = AuditSeverity.FIXABLE,
                    title = "重複した予定が ${dupCount} 件あります",
                    detail = "「自動修復」で重複を整理し、タイムラインをスッキリ保てます"
                )
            )
        }

        val tightBuffers = findTightBuffers(timeline)
        if (tightBuffers.isNotEmpty()) {
            score -= (tightBuffers.size * 5).coerceAtMost(20)
            issues.add(
                PreTripAuditIssue(
                    id = "tight_buffer",
                    severity = AuditSeverity.WARN,
                    title = "乗換・移動の余裕が短い区間が ${tightBuffers.size} 件",
                    detail = tightBuffers.first().let {
                        "Day ${it.day}: 「${it.fromLabel}」→「${it.toLabel}」（間隔 ${it.gapMinutes} 分）"
                    }
                )
            )
        }

        val unreservedMeals = foodPlans.count { !it.isReserved }
        if (unreservedMeals > 0) {
            score -= (unreservedMeals * 3).coerceAtMost(12)
            issues.add(
                PreTripAuditIssue(
                    id = "unreserved_meals",
                    severity = AuditSeverity.WARN,
                    title = "未予約の食事プランが ${unreservedMeals} 件あります",
                    detail = "混雑日や連休中は事前予約・代替店メモがあると安心です"
                )
            )
        }

        val done = checklist.count { it.isChecked }
        val total = checklist.size
        if (total > 0 && done < total) {
            val remaining = total - done
            score -= ((remaining.toFloat() / total.toFloat()) * 15f).toInt()
            issues.add(
                PreTripAuditIssue(
                    id = "packing_remaining",
                    severity = AuditSeverity.WARN,
                    title = "持ち物チェックが残り ${remaining} 件あります",
                    detail = "出発前に ${done}/${total} 件完了しています"
                )
            )
        }

        val finalScore = score.coerceIn(0, 100)
        val badge = when {
            legacyOrderCount > 0 || dupCount > 0 -> "NEEDS_FIX"
            finalScore >= 85 -> "READY"
            else -> "CHECK"
        }

        if (issues.isEmpty()) {
            issues.add(
                PreTripAuditIssue(
                    id = "all_good",
                    severity = AuditSeverity.OK,
                    title = "出発準備はバッチリです",
                    detail = "予定順・重複・持ち物・食事のチェックに問題はありません"
                )
            )
        }

        return PreTripAuditReport(
            badge = badge,
            score = finalScore,
            legacySortOrderCount = legacyOrderCount,
            duplicateTimelineCount = dupCount,
            tightBufferAlerts = tightBuffers,
            unreservedMealCount = unreservedMeals,
            checklistDone = done,
            checklistTotal = total,
            issues = issues,
            checkedAtMs = nowMs
        )
    }
}
