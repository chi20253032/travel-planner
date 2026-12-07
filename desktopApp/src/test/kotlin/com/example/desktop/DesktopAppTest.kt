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
        val syncService = DesktopFirebaseSyncService(tempDir.resolve("auth_session.json"))
        val controller = DesktopPlannerController(jsonFile, syncService)

        val initial = controller.uiState.value
        assertTrue(initial.plans.isNotEmpty())
        assertTrue(initial.timeline.isNotEmpty())
        assertTrue(initial.members.isNotEmpty())

        controller.setTheme(ExpressiveThemeId.KYOTO_MATCHA)
        controller.setDarkMode(true)
        controller.setAppLanguage(AppLanguage.EN)
        controller.addTimelineItem(2, "11:15", "Kyoto Aquarium", "Kids rest")
        controller.addExpense("Train tickets", 8400L, initial.members.first().name, "全員", "交通")

        val reloaded = DesktopPlannerController(
            jsonFile,
            DesktopFirebaseSyncService(tempDir.resolve("auth_session.json"))
        ).uiState.value
        assertEquals(ExpressiveThemeId.KYOTO_MATCHA, reloaded.prefs.themeId)
        assertTrue(reloaded.prefs.isDarkMode)
        assertEquals("en", reloaded.prefs.appLanguageCode)
        assertTrue(reloaded.timeline.any { it.activity == "Kyoto Aquarium" })
        assertTrue(reloaded.settlementSummary.totalExpense >= 8400L)
    }

    @Test
    fun undoRedoAndSearchWorkOnDesktopController() {
        val tempDir = Files.createTempDirectory("ftp_desktop_undo")
        val controller = DesktopPlannerController(
            tempDir.resolve("state.json"),
            DesktopFirebaseSyncService(tempDir.resolve("auth_session.json"))
        )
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

    @Test
    fun launchFlagsDetectInstallerUninstallerAndPortableModes() {
        val setupByArg = parseDesktopLaunchFlags(arrayOf("--setup", "--smoke-test"))
        assertTrue(setupByArg.setupMode)
        assertFalse(setupByArg.uninstallMode)
        assertTrue(setupByArg.smokeTest)

        val setupBySourceDir = parseDesktopLaunchFlags(arrayOf("--source-dir", "/tmp/pkg"))
        assertTrue(setupBySourceDir.setupMode)
        assertFalse(setupBySourceDir.uninstallMode)
        assertEquals("pkg", setupBySourceDir.sourceDir?.fileName?.toString())

        val setupByExeHint = parseDesktopLaunchFlags(
            args = emptyArray(),
            exePathHint = "C:\\Users\\demo\\Downloads\\FamilyTravelPlannerSetup.exe"
        )
        assertTrue(setupByExeHint.setupMode)
        assertFalse(setupByExeHint.uninstallMode)

        val uninstall = parseDesktopLaunchFlags(arrayOf("--uninstall"))
        assertTrue(uninstall.setupMode)
        assertTrue(uninstall.uninstallMode)

        val portable = parseDesktopLaunchFlags(
            args = emptyArray(),
            exePathHint = "C:\\Program Files\\FamilyTravelPlanner\\FamilyTravelPlanner.exe"
        )
        assertFalse(portable.setupMode)
        assertFalse(portable.uninstallMode)
    }

    @Test
    fun pkceHelperAndFirestoreSyncConfigAreValid() {
        val verifier = DesktopOAuthPkceHelper.generateCodeVerifier()
        assertTrue(verifier.length >= 43)
        assertFalse(verifier.contains("="))
        assertFalse(verifier.contains("+"))
        assertFalse(verifier.contains("/"))

        val challenge1 = DesktopOAuthPkceHelper.generateCodeChallengeS256(verifier)
        val challenge2 = DesktopOAuthPkceHelper.generateCodeChallengeS256(verifier)
        assertEquals(challenge1, challenge2)
        assertEquals(43, challenge1.length)

        val authUrl = DesktopOAuthPkceHelper.buildGoogleAuthorizeUrl(
            clientId = DesktopFirebaseSyncService.DEFAULT_GOOGLE_WEB_CLIENT_ID,
            redirectUri = "http://127.0.0.1:45678/callback",
            state = "state123",
            codeChallenge = challenge1
        )
        assertTrue(authUrl.startsWith("https://accounts.google.com/o/oauth2/v2/auth?"))
        assertTrue(authUrl.contains("code_challenge_method=S256"))
        assertTrue(authUrl.contains("state=state123"))

        val parsed = DesktopOAuthPkceHelper.parseQueryParams("code=abc%2F123&state=state123")
        assertEquals("abc/123", parsed["code"])
        assertEquals("state123", parsed["state"])

        assertEquals("FAM-AB12CD", DesktopFirebaseSyncService.normalizeFamCode(" ab12cd "))
        assertTrue(DesktopFirebaseSyncService.isValidFamCode("FAM-AB12CD"))
        assertFalse(DesktopFirebaseSyncService.isValidFamCode("INVALID"))
        assertTrue(DesktopFirebaseSyncService.isValidFamCode(DesktopFirebaseSyncService.generateFamCode()))

        val base = DesktopFirebaseSyncService.firestoreBaseUrl()
        assertTrue(base.contains(DesktopFirebaseSyncService.FIREBASE_PROJECT_ID))
        assertTrue(base.contains(DesktopFirebaseSyncService.FIRESTORE_DATABASE_ID))
    }

    @Test
    fun desktopSignInDialogStateAndValidationWorkCleanly() {
        val tempDir = Files.createTempDirectory("ftp_desktop_auth")
        val controller = DesktopPlannerController(
            tempDir.resolve("planner_state.json"),
            DesktopFirebaseSyncService(tempDir.resolve("auth_session.json"))
        )

        assertTrue(controller.googleAuthState.value.isAvailable)
        assertFalse(controller.googleAuthState.value.isSignedIn)
        assertFalse(controller.showSignInDialog.value)

        controller.requestGoogleSignIn()
        assertTrue(controller.showSignInDialog.value)

        controller.signInWithEmail(" ", "123", createAccount = false)
        var deadline = System.currentTimeMillis() + 3_000L
        while (controller.signInError.value == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
        }
        assertNotNull(controller.signInError.value)

        controller.signInWithGoogleIdToken("   ")
        deadline = System.currentTimeMillis() + 3_000L
        while ((controller.signInError.value == null || controller.googleAuthState.value.isBusy) &&
            System.currentTimeMillis() < deadline
        ) {
            Thread.sleep(20)
        }
        assertNotNull(controller.signInError.value)

        controller.dismissSignInDialog()
        assertFalse(controller.showSignInDialog.value)
        assertEquals(null, controller.signInError.value)
    }
}
