package com.example.desktop

import com.example.core.i18n.AppLanguage
import com.example.data.prefs.ExpressiveThemeId
import com.example.shared.AppBuildInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class DesktopAppTest {

    @Test
    fun starterStateAndPersistenceWorkCleanly() {
        val tempDir = Files.createTempDirectory("ftp_desktop_test")
        val jsonFile = tempDir.resolve("planner_state.json")
        val controller = DesktopPlannerController(jsonFile)

        val initial = controller.uiState.value
        assertTrue(initial.plans.isNotEmpty())
        assertTrue(initial.timeline.isNotEmpty())
        assertTrue(initial.members.isNotEmpty())

        controller.setTheme(ExpressiveThemeId.KYOTO_MATCHA)
        controller.setDarkMode(true)
        controller.setAppLanguage(AppLanguage.EN)
        controller.addTimelineItem(2, "11:15", "Kyoto Aquarium", "Kids rest")
        controller.addExpense("Train tickets", 8400L, initial.members.first().name, "全員", "交通")

        val reloaded = DesktopPlannerController(jsonFile).uiState.value
        assertEquals(ExpressiveThemeId.KYOTO_MATCHA, reloaded.prefs.themeId)
        assertTrue(reloaded.prefs.isDarkMode)
        assertEquals("en", reloaded.prefs.appLanguageCode)
        assertTrue(reloaded.timeline.any { it.activity == "Kyoto Aquarium" })
        assertTrue(reloaded.settlementSummary.totalExpense >= 8400L)
    }

    @Test
    fun undoRedoAndSearchWorkOnDesktopController() {
        val tempDir = Files.createTempDirectory("ftp_desktop_undo")
        val controller = DesktopPlannerController(tempDir.resolve("state.json"))
        val beforeCount = controller.uiState.value.timeline.size

        controller.addTimelineItem(1, "16:45", "Test Tea Lounge", "Buffer")
        assertEquals(beforeCount + 1, controller.uiState.value.timeline.size)
        assertTrue(controller.canUndoTimeline.value)

        val hits = controller.searchEverything("Tea Lounge")
        assertTrue(hits.isNotEmpty())

        controller.undoTimeline()
        assertEquals(beforeCount, controller.uiState.value.timeline.size)
        assertTrue(controller.canRedoTimeline.value)

        controller.redoTimeline()
        assertEquals(beforeCount + 1, controller.uiState.value.timeline.size)
    }

    @Test
    fun preInstallConfigPreservesPreferencesAndOwnerName() {
        val tempDir = Files.createTempDirectory("ftp_setup_test")
        val statePath = tempDir.resolve("planner_state.json")

        val saved = DesktopStorage.writePreInstallConfig(
            storagePath = statePath,
            language = AppLanguage.JA,
            themeId = ExpressiveThemeId.TAISHO_ROMAN,
            darkMode = true,
            oledBlack = false,
            ownerName = "Kenji",
            includeStarterTrip = false
        )
        assertEquals("ja", saved.prefs.appLanguageCode)
        assertEquals(ExpressiveThemeId.TAISHO_ROMAN, saved.prefs.themeId)
        assertTrue(saved.prefs.isDarkMode)
        assertTrue(saved.prefs.onboardingCompleted)
        assertFalse(saved.plans.isNotEmpty())
        assertEquals("Kenji", saved.members.first().name)
        assertNotNull(DesktopStorage.loadOrCreate(statePath))
    }

    @Test
    fun smokeCheckAndVersionAreConsistent() {
        assertEquals("6.3.0", AppBuildInfo.APP_VERSION_NAME)
        assertEquals(12, AppBuildInfo.APP_VERSION_CODE)
        runDesktopSmokeChecks(setupMode = false)
        runDesktopSmokeChecks(setupMode = true)
    }
}
