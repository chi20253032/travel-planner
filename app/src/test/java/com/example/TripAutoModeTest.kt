package com.example

import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.ExpressiveThemeId
import com.example.domain.SystemTripSnapshot
import com.example.domain.TripAutoAction
import com.example.domain.TripAutoMode
import com.example.domain.TripBrightnessTheme
import com.example.domain.TripColor
import com.example.domain.TripLook
import com.example.domain.TripModeEngine
import com.example.domain.TripTextSize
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

    private fun decide(prefs: AppPreferencesState, today: String, phone: Boolean = false, plans: List<TravelPlan> = listOf(plan), smart: TripModePreset? = null) =
        TripAutoMode.decide(prefs, plans, phone, smart) { start ->
            runCatching { ChronoUnit.DAYS.between(LocalDate.parse(today), LocalDate.parse(start)) }.getOrNull()
        }

    @Test
    fun tripLengthIsReadFromCommonLabels() {
        mapOf(
            "2泊3日" to 3, "1泊" to 2, "２日間" to 2, "日帰り" to 1, "3 days" to 3, "2 nights" to 3,
            "2 nights / 3 days" to 3, "3天2晚" to 3, "2박 3일" to 3, "3 Tage" to 3, "3 jours" to 3, "4" to 4, "" to 1,
            "一泊二日" to 2, "三泊" to 4, "十日間" to 10, "二泊 三日" to 3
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
        val applied = on.copy(tripModePreset = "UI_ONLY", tripModeSnapshotJson = "{}", tripPhoneApplied = TripLook().signature(TripModePreset.UI_ONLY))
        assertEquals(TripAutoAction.None, decide(applied, "2026-12-24", phone = true))
        // The preset or look changed while the phone was unreachable.
        assertEquals(TripAutoAction.ApplyToPhone, decide(applied.copy(tripModePreset = "NIGHT_REST"), "2026-12-24", phone = true))
        assertEquals(TripAutoAction.ApplyToPhone, decide(applied.copy(tripColorCode = "SAKURA"), "2026-12-24", phone = true))
        val pending = AppPreferencesState(tripModeSnapshotJson = "{}")
        assertEquals(TripAutoAction.None, decide(pending, "2026-12-27"))
        assertEquals(TripAutoAction.RestorePhone, decide(pending, "2026-12-27", phone = true))
    }

    private fun stop(day: Int, time: String, activity: String) = TimelineItem(travelId = 1, day = day, time = time, activity = activity)
    private val stops = listOf(
        stop(1, "9:00", "新幹線で京都へ"), stop(1, "11:30", "清水寺"), stop(1, "23:00", "夜行バス"), stop(2, "7:00", "朝食")
    )

    private fun smart(day: Int?, hour: Int, minute: Int = 0, battery: Int = 80, charging: Boolean = false, current: TripModePreset = TripModePreset.OFF) =
        TripAutoMode.smartPreset(current, day, stops, hour * 60 + minute, battery, charging)

    @Test
    fun smartModeFollowsItineraryTimeAndBattery() {
        assertEquals(TripModePreset.OUTDOOR_ACTIVE, smart(1, 8))
        assertEquals(TripModePreset.TRANSIT_BALANCED, smart(1, 8, 50))
        assertEquals(TripModePreset.TRANSIT_BALANCED, smart(1, 11, 0))
        assertEquals(TripModePreset.OUTDOOR_ACTIVE, smart(1, 11, 30))
        assertEquals(TripModePreset.NIGHT_REST, smart(1, 22))
        assertEquals("overnight bus continues past midnight", TripModePreset.TRANSIT_BALANCED, smart(2, 1))
        assertEquals(TripModePreset.NIGHT_REST, smart(2, 4))
        assertEquals("no trip, no itinerary", TripModePreset.OUTDOOR_ACTIVE, smart(null, 9))
        assertEquals(TripModePreset.BATTERY_SAVER, smart(1, 9, battery = 20))
        assertEquals(TripModePreset.TRANSIT_BALANCED, smart(1, 9, battery = 20, charging = true))
        assertEquals(TripModePreset.TRANSIT_BALANCED, smart(1, 9, battery = 25))
        assertEquals(TripModePreset.BATTERY_SAVER, smart(1, 9, battery = 25, current = TripModePreset.BATTERY_SAVER))
        assertEquals(TripModePreset.TRANSIT_BALANCED, smart(1, 9, battery = -1))
    }

    @Test
    fun smartModeSwitchesOnlyWhileOnAndStillEndsWithTheTrip() {
        val on = AppPreferencesState(tripModeEnabled = true, tripModePreset = "OUTDOOR_ACTIVE", tripAutoActiveKey = key, tripSmartMode = true)
        val night = TripModePreset.NIGHT_REST
        assertEquals(TripAutoAction.SwitchTo(night), decide(on, "2026-12-24", smart = night))
        assertEquals(TripAutoAction.None, decide(on.copy(tripModePreset = night.code), "2026-12-24", smart = night))
        assertEquals(TripAutoAction.TurnOff, decide(on, "2026-12-26", smart = night))
        assertEquals(TripAutoAction.SwitchTo(night), decide(on.copy(tripAutoMode = false), "2026-12-26", smart = night))
        assertEquals(TripAutoAction.None, decide(AppPreferencesState(tripSmartMode = true, tripAutoMode = false), "2026-12-24", smart = night))
    }

    @Test
    fun progressShowsDayAndNextStop() {
        fun label(today: String, minutes: Int) = TripAutoMode.progressLabel(plan, stops, minutes) {
            ChronoUnit.DAYS.between(LocalDate.parse(today), LocalDate.parse(it))
        }
        assertNull(label("2026-12-22", 600))
        assertEquals("1日目／全3日 ・ 次 11:30 清水寺", label("2026-12-23", 600))
        assertEquals("1日目／全3日 ・ 次 2日目 7:00 朝食", label("2026-12-23", 23 * 60 + 30))
        assertEquals("3日目／全3日 ・ この先の予定はありません", label("2026-12-25", 600))
    }

    @Test
    fun chosenLookIsAppliedAndKeepMeansUntouched() {
        val look = TripLook(TripColor.SAKURA, TripTextSize.EXTRA_LARGE, TripBrightnessTheme.DARK)
        val cmds = TripModeEngine.buildPhoneUiCommands(TripModePreset.UI_ONLY, phone, look).associate { it.key to it.value }
        assertTrue(cmds.getValue(TripModeEngine.THEME_OVERLAY_KEY).contains("EC4899"))
        assertEquals("1.3", cmds["font_scale"])
        assertEquals("yes", cmds["night"])
        val keep = TripLook(TripColor.KEEP, TripTextSize.KEEP, TripBrightnessTheme.KEEP)
        assertTrue(TripModeEngine.buildPhoneUiCommands(TripModePreset.OUTDOOR_ACTIVE, phone, keep).isEmpty())
        val prefs = AppPreferencesState(tripModeEnabled = true, tripModePreset = "NIGHT_REST")
        assertTrue(prefs.withTripAppUi().isDarkMode)
        assertEquals(prefs.copy(tripThemeCode = "KEEP", tripColorCode = "KEEP", tripTextSizeCode = "KEEP").themeId,
            prefs.copy(tripThemeCode = "KEEP", tripColorCode = "KEEP", tripTextSizeCode = "KEEP").withTripAppUi().themeId)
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
