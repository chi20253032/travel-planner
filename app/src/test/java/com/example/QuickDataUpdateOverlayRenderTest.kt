package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.data.prefs.ExpressiveThemeId
import com.example.service.QuickDataUpdatePhase
import com.example.service.QuickDataUpdateService
import com.example.service.UpdateScreenLayout
import com.example.service.UpdateScreenThemeConfig
import com.example.ui.features.QuickDataUpdateStartupOverlay
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Renders the startup overlay with server-delivered accent colors, which used to crash on launch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ja-rJP-w411dp-h915dp-xxhdpi")
class QuickDataUpdateOverlayRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun assertOverlayRenders(theme: UpdateScreenThemeConfig) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FamilyTravelExpressiveTheme(
                themeId = ExpressiveThemeId.SAKURA_INDIGO,
                isDark = false,
                oledBlack = false,
                fontScale = 1f
            ) {
                QuickDataUpdateStartupOverlay(
                    phase = QuickDataUpdatePhase.Checking(),
                    currentRevision = "bundled",
                    onDismiss = {},
                    sduiTheme = theme
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.onNodeWithTag("quick_data_update_overlay", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun publishedManifestThemeRendersWithoutCrashing() {
        val file = listOf(File("data-patch/manifest.json"), File("../data-patch/manifest.json")).first { it.isFile }
        val manifest = QuickDataUpdateService.parseManifest(file.readText(Charsets.UTF_8))
        assertOverlayRenders(requireNotNull(manifest?.updateScreen))
    }

    @Test
    fun glassCardWithCustomAccentRendersWithoutCrashing() {
        assertOverlayRenders(
            UpdateScreenThemeConfig(layout = UpdateScreenLayout.GLASS_CARD.name, accentHex = "#FFFFFF")
        )
    }
}
