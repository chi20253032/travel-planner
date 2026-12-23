package com.example

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.AppSettingsDataStore
import com.example.domain.withTripAppUi
import com.example.ui.features.TripModeControlCenterCard
import com.example.ui.features.TripModeLiveBanner
import com.example.ui.viewmodel.TravelViewModel
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ja-rJP-w411dp-h2000dp-xhdpi")
class TripModeCardRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun smartModeAndLookCanBeChosenFromTheCard() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TravelViewModel(app)
        val settings = AppSettingsDataStore(app)
        fun waitFor(condition: (AppPreferencesState) -> Boolean) = composeRule.waitUntil(10_000L) {
            ShadowLooper.idleMainLooper()
            val saved = runBlocking { settings.stateFlow.first() }
            condition(saved) && condition(vm.uiState.value.prefs)
        }
        waitFor { true }
        composeRule.setContent {
            val state by vm.uiState.collectAsState()
            val look = state.prefs.withTripAppUi()
            FamilyTravelExpressiveTheme(look.themeId, look.isDarkMode, false, look.fontScale) {
                Surface {
                    Column(androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())) {
                        TripModeLiveBanner(vm, onOpenControlCenter = {})
                        TripModeControlCenterCard(vm)
                    }
                }
            }
        }
        composeRule.onNodeWithTag("trip_mode_smart").performScrollTo().performClick()
        waitFor { it.tripModeEnabled && it.tripSmartMode }
        composeRule.onNodeWithTag("trip_color_sakura").performScrollTo().performClick()
        waitFor { it.tripColorCode == "SAKURA" }
        composeRule.onNodeWithTag("trip_mode_preset_night").performScrollTo().performClick()
        waitFor { it.tripModePreset == "NIGHT_REST" && !it.tripSmartMode }
        composeRule.onNodeWithTag("trip_mode_live_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("trip_mode_control_center_card").captureRoboImage("build/trip_mode_card.png")
        composeRule.onNodeWithTag("trip_mode_live_banner").captureRoboImage("build/trip_mode_banner.png")
        composeRule.onNodeWithTag("trip_mode_quick_toggle").performClick()
        waitFor { !it.tripModeEnabled }
        runBlocking { settings.setTripLook(com.example.domain.TripLook()) }
    }
}
