package com.example

import com.example.data.models.ChecklistItem
import com.example.data.models.FoodPlan
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import com.example.domain.AuditSeverity
import com.example.domain.SystemTripSnapshot
import com.example.domain.TripModeEngine
import com.example.domain.TripModePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripModeEngineTest {

    @Test
    fun strictAllowlist_acceptsSafeSettingsAndRejectsInjectionOrOutOfRange() {
        assertTrue(TripModeEngine.validateSystemSetting("system", "screen_off_timeout", "300000"))
        assertTrue(TripModeEngine.validateSystemSetting("system", "screen_brightness", "215"))
        assertTrue(TripModeEngine.validateSystemSetting("system", "screen_brightness_mode", "0"))
        assertTrue(TripModeEngine.validateSystemSetting("global", "window_animation_scale", "0.5"))
        assertTrue(TripModeEngine.validateSystemSetting("global", "low_power", "1"))
        assertTrue(TripModeEngine.validateSystemSetting("secure", "location_mode", "3"))

        // Reject shell injection & disallowed keys/namespaces
        assertFalse(TripModeEngine.validateSystemSetting("system", "screen_off_timeout", "300000; reboot"))
        assertFalse(TripModeEngine.validateSystemSetting("global", "adb_enabled", "1"))
        assertFalse(TripModeEngine.validateSystemSetting("secure", "enabled_accessibility_services", "evil"))
        assertFalse(TripModeEngine.validateSystemSetting("shell", "screen_brightness", "100"))
        assertFalse(TripModeEngine.validateSystemSetting("system", "screen_brightness", "999"))
        assertFalse(TripModeEngine.validateSystemSetting("system", "screen_brightness", "0"))
        assertFalse(TripModeEngine.validateSystemSetting("system", "screen_off_timeout", "500"))
        assertFalse(TripModeEngine.validateSystemSetting("global", "window_animation_scale", "5.0"))
        assertFalse(TripModeEngine.validateSystemSetting("global", "window_animation_scale", "NaN"))
        assertFalse(TripModeEngine.validateSystemSetting("global", "low_power", "2"))
        assertFalse(TripModeEngine.validateSystemSetting("system", "screen_brightness", "null"))

        assertTrue(TripModeEngine.validateDndMode("priority"))
        assertTrue(TripModeEngine.validateDndMode("off"))
        assertFalse(TripModeEngine.validateDndMode("priority; pm clear"))
    }

    @Test
    fun parseSettingSpec_parsesValidAndDropsMalformed() {
        val ok = TripModeEngine.parseSettingSpec("system:screen_brightness=180")
        assertNotNull(ok)
        assertEquals("system", ok?.namespace)
        assertEquals("screen_brightness", ok?.key)
        assertEquals("180", ok?.value)

        assertNull(TripModeEngine.parseSettingSpec("system:screen_brightness=0"))
        assertNull(TripModeEngine.parseSettingSpec("bad_format"))
        assertNull(TripModeEngine.parseSettingSpec("global:unknown_key=1"))
    }

    @Test
    fun allPresetsProduceOnlyValidatedAllowlistedCommands() {
        TripModePreset.entries.forEach { preset ->
            val cmds = TripModeEngine.buildPresetCommands(preset)
            if (preset == TripModePreset.OFF || preset == TripModePreset.UI_ONLY) {
                assertTrue(cmds.isEmpty())
            } else {
                assertTrue("Expected commands for $preset", cmds.isNotEmpty())
                cmds.forEach { spec ->
                    assertTrue(
                        "Invalid spec ${spec.encode()} in preset $preset",
                        TripModeEngine.validateSystemSetting(spec.namespace, spec.key, spec.value)
                    )
                }
            }
        }
    }

    @Test
    fun snapshotRoundTripAndRestoreCommandsPreserveOriginalValues() {
        val raw = "OK:screen_off_timeout=60000|screen_brightness=120|screen_brightness_mode=1|window_animation_scale=1.0|transition_animation_scale=1.0|animator_duration_scale=1.0|low_power=0|location_mode=3|zen_mode=0"
        val parsed = TripModeEngine.parseSnapshotPayload(raw, capturedAtMs = 12345L)
        assertNotNull(parsed)
        assertEquals("60000", parsed?.screenOffTimeoutMs)
        assertEquals("off", parsed?.dndMode)

        val json = TripModeEngine.encodeSnapshotJson(parsed!!)
        val decoded = TripModeEngine.decodeSnapshotJson(json)
        assertEquals(parsed, decoded)

        val restoreCmds = TripModeEngine.buildRestoreCommands(decoded!!)
        assertEquals(8, restoreCmds.size)
        assertTrue(restoreCmds.any { it.key == "screen_off_timeout" && it.value == "60000" })
        assertTrue(restoreCmds.any { it.key == "screen_brightness_mode" && it.value == "1" })
        assertEquals("off", TripModeEngine.resolveRestoreDndMode(decoded))
    }

    @Test
    fun statusPayloadParsesBatteryStorageAndSettings() {
        val raw = "OK:uid=2000|battery_pct=84|charging=true|free_mb=12288|screen_off_timeout=300000|screen_brightness=215|screen_brightness_mode=0|window_animation_scale=0.5|low_power=0|zen_mode=1|location_mode=3"
        val status = TripModeEngine.parseStatusPayload(raw, updatedAtMs = 999L)
        assertNotNull(status)
        assertEquals(84, status?.batteryPercent)
        assertEquals(true, status?.isCharging)
        assertEquals(12288L, status?.freeStorageMb)
        assertEquals(300000, status?.screenOffTimeoutMs)
        assertEquals("priority", status?.dndMode)
        assertEquals("0.5", status?.windowAnimScale)
        assertEquals(2000, status?.shizukuUid)
    }

    @Test
    fun preTripAuditDetectsTightBuffersLegacyOrderAndDuplicates() {
        val plan = TravelPlan(
            id = 1,
            title = "冬休み家族旅行",
            destinations = "京都",
            year = "2026",
            days = "2日間",
            transport = "新幹線",
            accommodation = "京都駅前ホテル",
            reservationStatus = "確定",
            memo = "",
            startDateString = "2026-12-23"
        )
        val timeline = listOf(
            TimelineItem(id = 1, travelId = 1, day = 1, time = "09:00", activity = "東京駅出発", sortOrder = 1),
            TimelineItem(id = 2, travelId = 1, day = 1, time = "09:10", activity = "売店で駅弁", sortOrder = 2),
            TimelineItem(id = 3, travelId = 1, day = 1, time = "09:10", activity = "売店で駅弁", sortOrder = 0)
        )
        val checklist = listOf(
            ChecklistItem(id = 1, travelId = 1, name = "保険証", isChecked = true),
            ChecklistItem(id = 2, travelId = 1, name = "モバイルバッテリー", isChecked = false)
        )
        val foods = listOf(
            FoodPlan(id = 1, travelId = 1, day = 1, mealType = "夕食", restaurantName = "京料理", time = "18:00", isReserved = false)
        )

        val report = TripModeEngine.runPreTripReadinessAudit(plan, timeline, checklist, foods)
        assertEquals("NEEDS_FIX", report.badge)
        assertTrue(report.hasAutoRepairableIssues)
        assertEquals(1, report.legacySortOrderCount)
        assertEquals(1, report.duplicateTimelineCount)
        assertTrue(report.tightBufferAlerts.isNotEmpty())
        assertEquals(10, report.tightBufferAlerts.first().gapMinutes)
        assertEquals(1, report.unreservedMealCount)
        assertTrue(report.issues.any { it.severity == AuditSeverity.FIXABLE })
    }

    @Test
    fun preTripAuditReportsReadyWhenPlanIsClean() {
        val plan = TravelPlan(
            id = 2,
            title = "温泉旅行",
            destinations = "箱根",
            year = "2026",
            days = "2日間",
            transport = "車",
            accommodation = "箱根湯本旅館",
            reservationStatus = "確定",
            memo = "",
            startDateString = "2026-12-23"
        )
        val timeline = listOf(
            TimelineItem(id = 1, travelId = 2, day = 1, time = "09:00", activity = "出発", sortOrder = 1),
            TimelineItem(id = 2, travelId = 2, day = 1, time = "11:00", activity = "箱根到着", sortOrder = 2)
        )
        val checklist = listOf(ChecklistItem(id = 1, travelId = 2, name = "着替え", isChecked = true))
        val foods = listOf(FoodPlan(id = 1, travelId = 2, day = 1, mealType = "昼食", restaurantName = "蕎麦", time = "12:00", isReserved = true))

        val report = TripModeEngine.runPreTripReadinessAudit(plan, timeline, checklist, foods)
        assertEquals("READY", report.badge)
        assertEquals(100, report.score)
        assertFalse(report.hasAutoRepairableIssues)
    }

    @Test
    fun restoreDndFallsBackToOffWhenMissingOrInvalid() {
        val snap = SystemTripSnapshot(dndMode = "invalid_mode", capturedAtMs = 1L)
        assertEquals("off", TripModeEngine.resolveRestoreDndMode(snap))
    }
}
