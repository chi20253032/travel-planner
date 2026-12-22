package com.example

import com.example.data.models.TravelPlan
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.ExpressiveThemeId
import com.example.domain.SystemTripSnapshot
import com.example.domain.TripAutoAction
import com.example.domain.TripAutoMode
import com.example.domain.TripModeEngine
import com.example.domain.TripModePreset
import com.example.domain.withTripAppUi
import com.example.receiver.TripModeAutoReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

class TripAutoModeTest {
    private val plan = TravelPlan(
        id = 1, title = "京都", destinations = "京都", year = "2026", days = "2泊3日", transport = "", accommodation = "",
        reservationStatus = "確定", memo = "", startDateString = "2026-12-23", syncId = "trip"
    )
    private val key = TripAutoMode.tripKey(plan)

    private fun decide(prefs: AppPreferencesState, today: String, phone: Boolean = false, plans: List<TravelPlan> = listOf(plan)) =
        TripAutoMode.decide(prefs, plans, phone) { start ->
            runCatching { ChronoUnit.DAYS.between(LocalDate.parse(today), LocalDate.parse(start)) }.getOrNull()
        }

    @Test
    fun tripLengthIsReadFromCommonLabels() {
        mapOf(
            "2泊3日" to 3, "1泊" to 2, "２日間" to 2, "日帰り" to 1, "3 days" to 3, "2 nights" to 3,
            "2 nights / 3 days" to 3, "3天2晚" to 3, "2박 3일" to 3, "3 Tage" to 3, "3 jours" to 3, "4" to 4, "" to 1
        ).forEach { (label, days) -> assertEquals(label, days, TripAutoMode.tripLengthDays(label)) }
    }

    @Test
    fun turnsOnFromFirstDayAndOffAfterLastDay() {
        val off = AppPreferencesState()
        assertEquals(TripAutoAction.None, decide(off, "2026-12-22"))
        assertEquals(TripAutoAction.TurnOn(key, plan), decide(off, "2026-12-23"))
        assertEquals(TripAutoAction.TurnOn(key, plan), decide(off, "2026-12-25"))
        assertEquals(TripAutoAction.None, decide(off, "2026-12-26"))
        val on = AppPreferencesState(tripModeEnabled = true, tripAutoActiveKey = key)
        assertEquals(TripAutoAction.None, decide(on, "2026-12-25"))
        assertEquals(TripAutoAction.TurnOff, decide(on, "2026-12-26"))
        assertEquals(TripAutoAction.TurnOff, decide(on, "2026-12-24", plans = emptyList()))
    }

    @Test
    fun respectsManualChoicesDisabledAutoAndUndecidedPlans() {
        assertEquals(TripAutoAction.None, decide(AppPreferencesState(tripAutoSuppressedKey = key), "2026-12-24"))
        assertEquals(TripAutoAction.None, decide(AppPreferencesState(tripAutoMode = false), "2026-12-24"))
        assertEquals(TripAutoAction.None, decide(AppPreferencesState(tripModeEnabled = true), "2026-12-20"))
        assertEquals(TripAutoAction.Adopt(key), decide(AppPreferencesState(tripModeEnabled = true), "2026-12-23"))
        assertEquals(
            TripAutoAction.None,
            decide(AppPreferencesState(), "2026-12-24", plans = listOf(plan.copy(reservationStatus = "検討中")))
        )
    }

    @Test
    fun catchesUpWithThePhoneOnceItIsReachable() {
        val on = AppPreferencesState(tripModeEnabled = true, tripAutoActiveKey = key)
        assertEquals(TripAutoAction.ApplyToPhone, decide(on, "2026-12-24", phone = true))
        assertEquals(TripAutoAction.None, decide(on.copy(tripModeSnapshotJson = "{}"), "2026-12-24", phone = true))
        val pending = AppPreferencesState(tripModeSnapshotJson = "{}")
        assertEquals(TripAutoAction.None, decide(pending, "2026-12-27"))
        assertEquals(TripAutoAction.RestorePhone, decide(pending, "2026-12-27", phone = true))
    }

    private val themeJson = """{"android.theme.customization.system_palette":"FF0000","x":"y"}"""
    private val phone = TripModeEngine.parseSnapshotPayload(
        "OK:screen_brightness=120|screen_brightness_mode=1|low_power=0|zen_mode=0|font_scale=1.0|" +
            "theme_customization_overlay_packages=$themeJson|night=auto|ui_captured=1",
        1L
    )!!

    @Test
    fun uiOnlyChangesAndRestoresNothingButTheLook() {
        val original = TripModeEngine.resolveOriginalSnapshot(null, phone, TripModePreset.UI_ONLY)!!
        val apply = TripModeEngine.buildActivationCommands(TripModePreset.UI_ONLY, original, switching = false)
        assertEquals(setOf("font_scale", TripModeEngine.THEME_OVERLAY_KEY), apply.map { it.key }.toSet())
        assertTrue(apply.first { it.key == TripModeEngine.THEME_OVERLAY_KEY }.value.contains("\"x\":\"y\""))
        apply.forEach { assertEquals(it, TripModeEngine.parseSettingSpec(it.encode())) }
        val restore = TripModeEngine.buildRestoreCommands(
            TripModeEngine.decodeSnapshotJson(TripModeEngine.encodeSnapshotJson(original))!!
        ).associate { it.key to it.value }
        assertEquals(
            mapOf("font_scale" to "1.0", TripModeEngine.THEME_OVERLAY_KEY to themeJson, "night" to "auto"), restore
        )
    }

    @Test
    fun switchingToUiOnlyPutsOtherSettingsBack() {
        val cmds = TripModeEngine.buildActivationCommands(TripModePreset.UI_ONLY, phone, switching = true).associate { it.key to it.value }
        assertEquals("120", cmds["screen_brightness"])
        assertEquals("0", cmds["low_power"])
        assertEquals("auto", cmds["night"])
        assertEquals("1.15", cmds["font_scale"])
        TripModePreset.entries.forEach {
            assertTrue(TripModeEngine.buildActivationCommands(it, phone, switching = true).size <= 16)
        }
    }

    @Test
    fun originalsAreNeverReplacedByTripValues() {
        val tripValues = phone.copy(screenBrightness = "215", fontScale = "1.15", themeOverlayJson = "{}", nightMode = "no")
        assertEquals(phone, TripModeEngine.resolveOriginalSnapshot(phone, tripValues, TripModePreset.UI_ONLY))
        val fromUiOnly = TripModeEngine.resolveOriginalSnapshot(phone.copy(uiOnly = true), tripValues, TripModePreset.OUTDOOR_ACTIVE)!!
        assertEquals("215", fromUiOnly.screenBrightness)
        assertEquals("1.0", fromUiOnly.fontScale)
        assertEquals(themeJson, fromUiOnly.themeOverlayJson)
        assertFalse(fromUiOnly.uiOnly)
        assertNull(TripModeEngine.resolveOriginalSnapshot(null, null, TripModePreset.UI_ONLY))
    }

    @Test
    fun missingThemeIsDeletedAndLargerTextIsKept() {
        val original = phone.copy(themeOverlayJson = null, fontScale = "1.3")
        assertTrue(TripModeEngine.buildRestoreCommands(original).any { it.value == TripModeEngine.UNSET_VALUE })
        assertFalse(TripModeEngine.buildPhoneUiCommands(TripModePreset.UI_ONLY, original).any { it.key == "font_scale" })
        assertTrue(TripModeEngine.buildPhoneUiCommands(TripModePreset.UI_ONLY, SystemTripSnapshot()).isEmpty())
        assertFalse(TripModeEngine.validateSystemSetting("secure", TripModeEngine.THEME_OVERLAY_KEY, "not json"))
        assertFalse(TripModeEngine.validateSystemSetting("uimode", "night", "yes; reboot"))
        assertFalse(TripModeEngine.validateSystemSetting("system", "screen_brightness", TripModeEngine.UNSET_VALUE))
    }

    @Test
    fun appLookIsDerivedWithoutTouchingTheSavedTheme() {
        val prefs = AppPreferencesState(themeId = ExpressiveThemeId.KYOTO_MATCHA)
        assertEquals(prefs, prefs.withTripAppUi())
        assertEquals(ExpressiveThemeId.SUNSET_RESORT, prefs.copy(tripModeEnabled = true).withTripAppUi().themeId)
        assertEquals(ExpressiveThemeId.KYOTO_MATCHA, prefs.copy(tripModeEnabled = true, tripAppTheme = false).withTripAppUi().themeId)
        assertEquals(TripModePreset.UI_ONLY, TripAutoMode.autoPreset(prefs))
        assertNotNull(TripModePreset.fromCode("UI_ONLY"))
    }

    @Test
    fun nextBackgroundCheckIsJustAfterMidnightInTheEvening() {
        val now = ZonedDateTime.parse("2026-12-22T21:00:00+09:00[Asia/Tokyo]")
        assertEquals(ZonedDateTime.parse("2026-12-23T00:05:00+09:00[Asia/Tokyo]"), TripModeAutoReceiver.nextCheck(now))
    }
}
