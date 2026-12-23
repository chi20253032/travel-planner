package com.example

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.AppSettingsDataStore
import com.example.domain.withTripAppUi
import com.example.domain.MealAmount
import com.example.domain.MealGuard
import com.example.ui.features.MealGuardCard
import com.example.ui.viewmodel.TravelViewModel
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ja-rJP-w411dp-h2000dp-xhdpi")
class MealGuardCardRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mealCanBeStartedLoggedAndUndoneFromTheCard() {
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
                        MealGuardCard(vm)
                    }
                }
            }
        }
        fun tap(tag: String) = composeRule.onNodeWithTag(tag).performScrollTo().performClick()
        runBlocking { settings.updateMealLog { "" } }
        waitFor { it.mealLogJson.isEmpty() }
        composeRule.onNodeWithTag("meal_guard_card").captureRoboImage("build/meal_card_ok.png")
        tap("meal_guard_start")
        waitFor { it.mealStartedAtMs > 0L }
        val alarms = app.getSystemService(android.app.AlarmManager::class.java)
        assertNotNull(Shadows.shadowOf(alarms).nextScheduledAlarm)
        tap("meal_guard_full")
        waitFor { it.mealStartedAtMs == 0L && MealGuard.decode(it.mealLogJson).map { e -> e.amount } == listOf(MealAmount.FULL) }
        composeRule.onNodeWithTag("meal_guard_card").captureRoboImage("build/meal_card_rest.png")
        tap("meal_guard_sick")
        waitFor { MealGuard.decode(it.mealLogJson).size == 2 }
        composeRule.onNodeWithTag("meal_guard_card").captureRoboImage("build/meal_card_sick.png")
        composeRule.onNodeWithTag("meal_guard_start").assertDoesNotExist()
        tap("meal_guard_undo")
        waitFor { MealGuard.decode(it.mealLogJson).size == 1 }
        runBlocking { settings.updateMealLog { "" } }
    }
}
