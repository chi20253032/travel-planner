package com.example.desktop

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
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
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.ModalFeature
import com.example.ui.screens.AnimatedIntroSplash
import com.example.ui.screens.DesktopCommandSignal
import com.example.ui.screens.MainShellScreen
import com.example.ui.screens.UnifiedOnboardingScreen
import com.example.ui.state.PlannerWidthClass
import java.awt.Dimension
import java.nio.file.Path

internal data class DesktopLaunchConfig(
    val smokeTest: Boolean = false,
    val setupMode: Boolean = false,
    val uninstallMode: Boolean = false,
    val sourceDir: Path? = null
)

internal fun parseDesktopLaunchFlags(
    args: Array<String>,
    exePathHint: String? = null
): DesktopLaunchConfig {
    var smokeTest = false
    var setupMode = false
    var uninstallMode = false
    var sourceDir: Path? = null

    var i = 0
    while (i < args.size) {
        when (args[i].lowercase()) {
            "--smoke-test" -> smokeTest = true
            "--setup" -> setupMode = true
            "--uninstall" -> {
                setupMode = true
                uninstallMode = true
            }
            "--source-dir" -> if (i + 1 < args.size) {
                sourceDir = Path.of(args[++i])
                // --source-dir is passed exclusively by SetupBootstrapper / Uninstall registry entry
                setupMode = true
            }
        }
        i++
    }

    val exeName = exePathHint?.substringAfterLast('\\')?.substringAfterLast('/')?.lowercase().orEmpty()
    if (exeName.contains("setup") || exeName.contains("uninstall")) {
        setupMode = true
        if (exeName.contains("uninstall")) uninstallMode = true
    }

    return DesktopLaunchConfig(
        smokeTest = smokeTest,
        setupMode = setupMode,
        uninstallMode = uninstallMode,
        sourceDir = sourceDir
    )
}

internal fun launchDesktopSetupWindow(
    uninstallMode: Boolean,
    sourceDir: Path? = null
) {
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
}

fun main(args: Array<String>) {
    val exeHint = runCatching { ProcessHandle.current().info().command().orElse(null) }.getOrNull()
    val config = parseDesktopLaunchFlags(args, exePathHint = exeHint)

    if (config.smokeTest) {
        runDesktopSmokeChecks(config.setupMode)
        return
    }

    if (config.setupMode) {
        launchDesktopSetupWindow(
            uninstallMode = config.uninstallMode,
            sourceDir = config.sourceDir
        )
        return
    }

    val controller = DesktopPlannerController()
    application {
        val state by controller.uiState.collectAsState()
        val googleAuth by controller.googleAuthState.collectAsState()
        val showSignInDialog by controller.showSignInDialog.collectAsState()
        val signInError by controller.signInError.collectAsState()
        val appLanguage = AppLanguage.fromCode(state.prefs.appLanguageCode)
        val strings = remember(appLanguage) { AppLocalization.stringsFor(appLanguage) }
        var showSplash by remember { mutableStateOf(true) }
        var commandSignal by remember { mutableStateOf(DesktopCommandSignal()) }
        val windowState = rememberWindowState(size = DpSize(1340.dp, 880.dp))

        fun emitCommand(
            tab: MainTab? = null,
            modal: ModalFeature? = null,
            dismissTopOverlay: Boolean = false
        ) {
            commandSignal = DesktopCommandSignal(
                nonce = commandSignal.nonce + 1,
                targetTab = tab,
                targetModal = modal,
                dismissTopOverlay = dismissTopOverlay
            )
        }

        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "${strings.appTitle} v${AppBuildInfo.APP_VERSION_NAME}",
            onPreviewKeyEvent = { event ->
                if (event.type != KeyEventType.KeyDown || showSplash || !state.prefs.onboardingCompleted) {
                    false
                } else {
                    val mod = event.isCtrlPressed || event.isMetaPressed
                    when {
                        event.key == Key.Escape -> {
                            if (showSignInDialog) {
                                controller.dismissSignInDialog()
                            } else {
                                emitCommand(dismissTopOverlay = true)
                            }
                            true
                        }
                        event.key == Key.F5 -> {
                            controller.refreshLocation(appLanguage)
                            controller.refreshWeather(appLanguage)
                            if (googleAuth.isSignedIn) controller.syncNow()
                            true
                        }
                        mod && event.key == Key.K -> {
                            emitCommand(modal = ModalFeature.CommandPalette)
                            true
                        }
                        mod && event.key == Key.Comma -> {
                            emitCommand(modal = ModalFeature.ThemeSettings)
                            true
                        }
                        mod && event.key == Key.P -> {
                            emitCommand(modal = ModalFeature.ShioriStudio(initialAiMode = false))
                            true
                        }
                        mod && event.isShiftPressed && event.key == Key.D -> {
                            controller.setDarkMode(!state.prefs.isDarkMode)
                            true
                        }
                        mod && event.isShiftPressed && event.key == Key.Z -> {
                            controller.redoTimeline()
                            true
                        }
                        mod && event.key == Key.Y -> {
                            controller.redoTimeline()
                            true
                        }
                        mod && event.key == Key.Z -> {
                            controller.undoTimeline()
                            true
                        }
                        mod && event.key == Key.One -> {
                            emitCommand(tab = MainTab.HOME); true
                        }
                        mod && event.key == Key.Two -> {
                            emitCommand(tab = MainTab.ITINERARY); true
                        }
                        mod && event.key == Key.Three -> {
                            emitCommand(tab = MainTab.FOOD_GOODS); true
                        }
                        mod && event.key == Key.Four -> {
                            emitCommand(tab = MainTab.WALLET_LOG); true
                        }
                        mod && event.key == Key.Five -> {
                            emitCommand(tab = MainTab.CARE); true
                        }
                        mod && event.key == Key.Six -> {
                            emitCommand(tab = MainTab.AI_CONCIERGE); true
                        }
                        mod && event.key == Key.Seven -> {
                            emitCommand(tab = MainTab.COLLAB_TOOLS); true
                        }
                        else -> false
                    }
                }
            }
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
                            isBookPosture = false,
                            desktopSignal = commandSignal
                        )
                    }

                    if (showSignInDialog) {
                        DesktopSignInDialog(
                            controller = controller,
                            isBusy = googleAuth.isBusy,
                            authError = signInError,
                            onDismiss = { controller.dismissSignInDialog() }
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
