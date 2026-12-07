package com.example.desktop

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.service.ShioriHtmlGenerator
import com.example.service.web.ShinkansenSeatCodec
import com.example.shared.AppBuildInfo
import com.example.ui.screens.AnimatedIntroSplash
import com.example.ui.screens.MainShellScreen
import com.example.ui.screens.UnifiedOnboardingScreen
import com.example.ui.state.PlannerWidthClass
import java.awt.Dimension
import java.nio.file.Path

fun main(args: Array<String>) {
    var smokeTest = false
    var setupMode = false
    var uninstallMode = false
    var sourceDir: Path? = null

    var i = 0
    while (i < args.size) {
        when (args[i].lowercase()) {
            "--smoke-test" -> smokeTest = true
            "--setup" -> setupMode = true
            "--uninstall" -> uninstallMode = true
            "--source-dir" -> if (i + 1 < args.size) {
                sourceDir = Path.of(args[++i])
            }
        }
        i++
    }

    if (smokeTest) {
        runDesktopSmokeChecks(setupMode)
        return
    }

    if (setupMode) {
        val resolvedSource = sourceDir ?: DesktopInstallerOps.detectOwnAppImageDir()
        application {
            val windowState = rememberWindowState(size = DpSize(940.dp, 680.dp))
            Window(
                onCloseRequest = ::exitApplication,
                state = windowState,
                title = "Family Travel Planner Setup v${AppBuildInfo.APP_VERSION_NAME}"
            ) {
                window.minimumSize = Dimension(780, 560)
                DesktopSetupScreen(
                    uninstallMode = uninstallMode,
                    sourceDir = resolvedSource,
                    onExit = ::exitApplication
                )
            }
        }
        return
    }

    val controller = DesktopPlannerController()
    application {
        val state by controller.uiState.collectAsState()
        val appLanguage = AppLanguage.fromCode(state.prefs.appLanguageCode)
        val strings = remember(appLanguage) { AppLocalization.stringsFor(appLanguage) }
        var showSplash by remember { mutableStateOf(true) }
        val windowState = rememberWindowState(size = DpSize(1280.dp, 860.dp))

        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "${strings.appTitle} v${AppBuildInfo.APP_VERSION_NAME}"
        ) {
            window.minimumSize = Dimension(920, 620)
            FamilyTravelExpressiveTheme(
                themeId = state.prefs.themeId,
                isDark = state.prefs.isDarkMode,
                oledBlack = state.prefs.oledBlack,
                fontScale = state.prefs.fontScale,
                flowingGradientsEnabled = state.prefs.flowingGradientsEnabled,
                gradientFlowSpeed = state.prefs.gradientFlowSpeed,
                appLanguage = appLanguage
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val widthClass = when {
                        maxWidth < 600.dp -> PlannerWidthClass.COMPACT
                        maxWidth < 840.dp -> PlannerWidthClass.MEDIUM
                        else -> PlannerWidthClass.EXPANDED
                    }
                    when {
                        showSplash -> AnimatedIntroSplash(onFinished = { showSplash = false })
                        !state.prefs.onboardingCompleted -> UnifiedOnboardingScreen(
                            currentThemeId = state.prefs.themeId,
                            isDarkMode = state.prefs.isDarkMode,
                            isOledBlack = state.prefs.oledBlack,
                            autoCheckUpdates = state.prefs.shizukuAutoCheckUpdates,
                            obtainiumInstalled = false,
                            selectedLanguageCode = state.prefs.appLanguageCode,
                            onSelectLanguage = { controller.setAppLanguage(it) },
                            onSelectTheme = { controller.setTheme(it) },
                            onToggleDarkMode = { controller.setDarkMode(it) },
                            onToggleOledBlack = { controller.setOledBlack(it) },
                            onToggleAutoCheckUpdates = { controller.setShizukuAutoCheckUpdates(it) },
                            onComplete = { name, role, avatar, prefs, tripTitle, tripDest, importCode ->
                                controller.completeOnboarding(
                                    name = name,
                                    familyRole = role,
                                    avatar = avatar,
                                    preferences = prefs,
                                    firstTripTitle = tripTitle,
                                    firstTripDest = tripDest,
                                    importShareCode = importCode
                                )
                            }
                        )
                        else -> MainShellScreen(
                            controller = controller,
                            widthClass = widthClass,
                            isBookPosture = false
                        )
                    }
                }
            }
        }
    }
}

internal fun runDesktopSmokeChecks(setupMode: Boolean) {
    AppLanguage.entries.forEach { lang ->
        val s = AppLocalization.stringsFor(lang)
        require(s.appTitle.isNotBlank()) { "Blank appTitle for $lang" }
        val setup = DesktopSetupI18n.stringsFor(lang)
        require(setup.title.isNotBlank() && setup.btnInstallNow.isNotBlank()) {
            "Blank setup strings for $lang"
        }
    }
    val starter = DesktopStorage.createStarterState(AppLanguage.JA, includeStarterTrip = true)
    require(starter.plans.isNotEmpty() && starter.timeline.isNotEmpty()) { "Starter state empty" }
    val seatsJson = ShinkansenSeatCodec.withSeats("", mapOf("C11-12A" to "Test"))
    require(ShinkansenSeatCodec.parseSeats(seatsJson)["C11-12A"] == "Test") { "Shinkansen seat codec failed" }
    val settlement = SettlementCalculator.compute(starter.expenses, starter.members)
    require(settlement.totalExpense >= 0L) { "Settlement invalid" }
    val html = ShioriHtmlGenerator.generate(
        plan = starter.plans.first(),
        timeline = starter.timeline,
        checklist = starter.checklist,
        members = starter.members,
        templateId = 0,
        customColor = "#4F46E5",
        customTitle = "",
        stickersList = emptyList(),
        sectionOrderList = listOf("timeline", "food", "packing", "budget", "notes"),
        webServerDataRevision = 1
    )
    require(html.contains("<!DOCTYPE html>") && html.contains("shioriRoot")) { "Shiori HTML invalid" }
    if (setupMode) {
        println("CMP_DESKTOP_SETUP_SMOKE_OK v${AppBuildInfo.APP_VERSION_NAME}")
    } else {
        println("CMP_DESKTOP_SMOKE_OK v${AppBuildInfo.APP_VERSION_NAME}")
    }
}
