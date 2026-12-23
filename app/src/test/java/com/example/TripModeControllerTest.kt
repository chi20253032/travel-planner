package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.core.i18n.AppLanguage
import com.example.data.db.AppDatabase
import com.example.data.models.TravelPlan
import com.example.data.prefs.AppSettingsDataStore
import com.example.domain.TripModePreset
import com.example.service.TripModeController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ja-rJP")
class TripModeControllerTest {

    @Test
    fun autoModeFollowsTripDatesAndManualOff() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val settings = AppSettingsDataStore(context)
        val dao = AppDatabase.getDatabase(context).travelDao()
        settings.setTripAutoMode(true)
        settings.setTripSmartMode(false)
        settings.setTripAutoPreset("")
        settings.setTripAutoKeys(activeKey = "", suppressedKey = "")
        settings.setTripModeState(enabled = false, presetCode = "OFF", snapshotJson = "")
        val plan = TravelPlan(
            title = "自動テスト旅行", destinations = "京都", year = "2026", days = "2日間", transport = "", accommodation = "",
            reservationStatus = "確定", memo = "", startDateString = LocalDate.now().toString()
        )
        val saved = plan.copy(id = dao.insertTravelPlan(plan).toInt())

        val on = TripModeController.runAuto(context, settings)
        assertTrue(on!!.message.contains("自動テスト旅行"))
        settings.stateFlow.first().let {
            assertTrue(it.tripModeEnabled)
            assertEquals(TripModePreset.UI_ONLY.code, it.tripModePreset)
        }
        assertNull(TripModeController.runAuto(context, settings))

        TripModeController.deactivateManually(context, settings, AppLanguage.JA)
        assertNull("must not turn back on after a manual off", TripModeController.runAuto(context, settings))
        assertFalse(settings.stateFlow.first().tripModeEnabled)

        TripModeController.activateManually(context, settings, TripModePreset.TRANSIT_BALANCED, AppLanguage.JA)
        dao.updateTravelPlan(saved.copy(startDateString = LocalDate.now().minusDays(2).toString()))
        assertNotNull(TripModeController.runAuto(context, settings))
        assertFalse(settings.stateFlow.first().tripModeEnabled)

        dao.updateTravelPlan(saved)
        TripModeController.setSmartMode(context, settings, true, AppLanguage.JA)
        settings.stateFlow.first().let { assertTrue(it.tripModeEnabled && it.tripSmartMode) }
        TripModeController.toggle(context, settings)
        settings.stateFlow.first().let { assertTrue(!it.tripModeEnabled && it.tripSmartMode) }
        TripModeController.toggle(context, settings)
        TripModeController.activateManually(context, settings, TripModePreset.UI_ONLY, AppLanguage.JA)
        settings.stateFlow.first().let { assertTrue(it.tripModeEnabled && !it.tripSmartMode) }
        TripModeController.activateManually(context, settings, TripModePreset.NIGHT_REST, AppLanguage.JA)
        assertEquals(TripModePreset.UI_ONLY.code, settings.stateFlow.first().tripAutoPreset)
        TripModeController.deactivateManually(context, settings, AppLanguage.JA)
        dao.deleteTravelPlan(saved)
    }
}
