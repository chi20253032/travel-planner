package com.example.desktop

import com.example.core.i18n.SaidText
import com.example.data.prefs.UiStyle
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.example.domain.withTripAppUi
import com.example.core.designsystem.FamilyTravelExpressiveTheme
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.V70Translations
import com.example.core.platform.PlatformDesktopUiBridge
import com.example.core.platform.fmt
import com.example.core.uikit.AuroraFlowBackground
import com.example.core.uikit.BehindSplash
import com.example.service.CloudShareCodeManager
import com.example.service.ShioriHtmlGenerator
import com.example.service.web.ShinkansenSeatCodec
import com.example.shared.AppBuildInfo
import com.example.ui.features.InteractiveMapModal
import com.example.ui.features.QuickDataUpdateStartupOverlay
import com.example.ui.features.ShioriPrintStudioModal
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.ModalFeature
import com.example.ui.screens.AnimatedIntroSplash
import com.example.ui.screens.DesktopCommandSignal
import com.example.ui.screens.DetachedFamilyChatWindowContent
import com.example.ui.screens.MainShellScreen
import com.example.ui.screens.UnifiedOnboardingScreen
import com.example.ui.state.PlannerWidthClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.awt.Dimension
import java.awt.FileDialog
import java.awt.Frame
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDropEvent
import java.io.File
import java.nio.file.Path
import java.util.Base64

internal data class DesktopLaunchConfig(
    val smokeTest: Boolean = false,
    val setupMode: Boolean = false,
    val uninstallMode: Boolean = false,
    val sourceDir: Path? = null,
    val updateDir: Path? = null
)

internal fun parseDesktopLaunchFlags(
    args: Array<String>,
    exePathHint: String? = null
): DesktopLaunchConfig {
    var smokeTest = false
    var setupMode = false
    var uninstallMode = false
    var sourceDir: Path? = null
    var update = false
    var installDir: Path? = null

    var i = 0
    while (i < args.size) {
        when (args[i].lowercase()) {
            "--update" -> {
                update = true
                setupMode = true
            }
            "--install-dir" -> if (i + 1 < args.size) installDir = runCatching { Path.of(args[++i]) }.getOrNull()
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
        sourceDir = sourceDir,
        updateDir = installDir.takeIf { update }
    )
}

internal fun launchDesktopSetupWindow(
    uninstallMode: Boolean,
    sourceDir: Path? = null,
    updateDir: Path? = null
) {
    val resolvedSource = sourceDir ?: DesktopInstallerOps.detectOwnAppImageDir()
    application {
        val windowState = rememberWindowState(position = WindowPosition(Alignment.Center), size = fitted(940, 680))
        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "${DesktopSetupI18n.stringsFor(AppLanguage.SYSTEM).title} ${AppBuildInfo.APP_VERSION_NAME}",
            icon = DesktopAppIcon.painter
        ) {
            LaunchedEffect(window) { DesktopAppIcon.putOn(window) }
            window.minimumSize = Dimension(780, 560)
            if (updateDir != null) DesktopUpdateScreen(resolvedSource, updateDir, onExit = ::exitApplication)
            else DesktopSetupScreen(
                uninstallMode = uninstallMode,
                sourceDir = resolvedSource,
                onExit = ::exitApplication
            )
        }
    }
}

private suspend fun processDroppedOrPickedFile(file: File, controller: DesktopPlannerController) {
    val name = file.name
    val lower = name.lowercase()
    val maxBytes = if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")) {
        6L * 1024L * 1024L
    } else {
        4L * 1024L * 1024L
    }
    val payload: Pair<String?, String?> = withContext(Dispatchers.IO) {
        if (!file.isFile || file.length() > maxBytes) {
            return@withContext null to null
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")) {
            val base64 = runCatching { Base64.getEncoder().encodeToString(file.readBytes()) }.getOrNull()
            null to base64
        } else {
            val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
            text to null
        }
    }
    controller.importExternalFileContent(name, payload.first, payload.second)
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
            sourceDir = config.sourceDir,
            updateDir = config.updateDir
        )
        return
    }

    val controller = DesktopPlannerController()
    controller.startTripAutoMode()
    application {
        val state by controller.uiState.collectAsState()
        // The weather of the trip that is open, and anew each hour while the window stands there.
        LaunchedEffect(state.activePlan?.id, state.activePlan?.destinations, state.activePlan?.homeLocation) {
            while (true) {
                controller.refreshWeather()
                kotlinx.coroutines.delay(60 * 60_000L)
            }
        }
        val look = state.prefs.withTripAppUi()
        val googleAuth by controller.googleAuthState.collectAsState()
        val showSignInDialog by controller.showSignInDialog.collectAsState()
        val signInError by controller.signInError.collectAsState()
        val appLanguage = AppLanguage.fromCode(state.prefs.appLanguageCode)
        val strings = remember(appLanguage) { AppLocalization.stringsFor(appLanguage) }
        val v70 = remember(appLanguage) { V70Translations.forLanguage(appLanguage) }
        var showSplash by remember { mutableStateOf(true) }
        var commandSignal by remember { mutableStateOf(DesktopCommandSignal()) }
        var showMapWindow by remember { mutableStateOf(false) }
        var showShioriWindow by remember { mutableStateOf(false) }
        var showChatWindow by remember { mutableStateOf(false) }
        val windowState = rememberWindowState(position = WindowPosition(Alignment.Center), size = fitted(1340, 880))
        val mapWindowState = rememberWindowState(position = WindowPosition(Alignment.Center), size = fitted(920, 720))
        val shioriWindowState = rememberWindowState(position = WindowPosition(Alignment.Center), size = fitted(980, 780))
        val chatWindowState = rememberWindowState(position = WindowPosition(Alignment.Center), size = fitted(680, 760))
        val appScope = rememberCoroutineScope()

        fun openDetached(key: String): Boolean {
            when (key.lowercase()) {
                "map" -> showMapWindow = true
                "shiori" -> showShioriWindow = true
                "chat" -> showChatWindow = true
                else -> return false
            }
            return true
        }

        var mainWindow by remember { mutableStateOf<java.awt.Window?>(null) }

        // The words of the tray follow the language of the app.
        DisposableEffect(appLanguage) {
            DesktopSystemTray.install(
                appTitle = strings.appTitle,
                language = appLanguage,
                onShowMainWindow = {
                    appScope.launch(Dispatchers.Main) {
                        windowState.isMinimized = false
                        // It may be open behind the windows of other programs.
                        mainWindow?.run { toFront(); requestFocus() }
                    }
                },
                onSyncNow = { appScope.launch(Dispatchers.Main) { if (googleAuth.isSignedIn) controller.syncNow() } },
                onOpenDetached = { key -> appScope.launch(Dispatchers.Main) { openDetached(key) } },
                onExit = { appScope.launch(Dispatchers.Main) { exitApplication() } }
            )
            onDispose { DesktopSystemTray.dispose() }
        }

        DisposableEffect(Unit) {
            PlatformDesktopUiBridge.openDetachedWindowHandler = ::openDetached
            controller.setDesktopNotificationHandler { title, body, urgent ->
                DesktopSystemTray.notify(title, body, urgent)
            }
            controller.closeForUpdate = { appScope.launch(Dispatchers.Main) { exitApplication() } }
            controller.lookForNewVersion()
            onDispose {
                controller.closeForUpdate = null
                PlatformDesktopUiBridge.openDetachedWindowHandler = null
                controller.setDesktopNotificationHandler(null)
            }
        }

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

        fun openImportDialog() {
            appScope.launch(Dispatchers.IO) {
                val dlg = FileDialog(null as Frame?, v70.desktopImportFileBtn, FileDialog.LOAD)
                dlg.isVisible = true
                val dir = dlg.directory
                val file = dlg.file
                if (!dir.isNullOrBlank() && !file.isNullOrBlank()) {
                    val picked = File(dir, file)
                    withContext(Dispatchers.Main) {
                        processDroppedOrPickedFile(picked, controller)
                    }
                }
            }
        }

        fun openExportJsonDialog() {
            appScope.launch(Dispatchers.IO) {
                val planIds = state.plans.map { it.id }
                val bundles = controller.buildPortableBundlesForPlans(planIds)
                val jsonText = CloudShareCodeManager.exportMultiToJson(bundles)
                val dlg = FileDialog(null as Frame?, SaidText.say("旅行をファイルに書き出す", strings.language), FileDialog.SAVE).apply {
                    file = "family-travel-plans.json"
                    isVisible = true
                }
                val dir = dlg.directory
                val file = dlg.file
                if (!dir.isNullOrBlank() && !file.isNullOrBlank()) {
                    File(dir, file).writeText(jsonText, Charsets.UTF_8)
                    controller.showToast(v70.desktopFileExportedFmt.fmt(file))
                }
            }
        }

        LaunchedEffect(windowState.isMinimized) { com.example.core.uikit.UiActivity.putAway = windowState.isMinimized }
        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "${strings.appTitle} v${AppBuildInfo.APP_VERSION_NAME}",
            icon = DesktopAppIcon.painter,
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
                        mod && event.isShiftPressed && event.key == Key.M -> {
                            showMapWindow = !showMapWindow
                            true
                        }
                        mod && event.isShiftPressed && event.key == Key.S -> {
                            showShioriWindow = !showShioriWindow
                            true
                        }
                        mod && event.isShiftPressed && event.key == Key.C -> {
                            showChatWindow = !showChatWindow
                            true
                        }
                        mod && event.key == Key.O -> {
                            openImportDialog()
                            true
                        }
                        mod && event.key == Key.E -> {
                            openExportJsonDialog()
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
            LaunchedEffect(window) { DesktopAppIcon.putOn(window) }
            SideEffect { mainWindow = window }
            DisposableEffect(window) {
                val dropTarget = DropTarget(
                    window,
                    DnDConstants.ACTION_COPY,
                    object : DropTargetAdapter() {
                        override fun drop(dtde: DropTargetDropEvent) {
                            runCatching {
                                dtde.acceptDrop(DnDConstants.ACTION_COPY)
                                val transferable = dtde.transferable
                                if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                                    @Suppress("UNCHECKED_CAST")
                                    val files = transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<File>
                                    files?.firstOrNull()?.let { firstFile ->
                                        appScope.launch(Dispatchers.Main) {
                                            processDroppedOrPickedFile(firstFile, controller)
                                        }
                                    }
                                }
                                dtde.dropComplete(true)
                            }.onFailure {
                                dtde.dropComplete(false)
                            }
                        }
                    },
                    true
                )
                onDispose {
                    runCatching { dropTarget.isActive = false }
                }
            }
            FamilyTravelExpressiveTheme(
                themeId = look.themeId,
                isDark = look.isDarkMode,
                oledBlack = state.prefs.oledBlack,
                uiStyle = UiStyle.fromCode(state.prefs.uiStyleCode),
                fontScale = look.fontScale,
                flowingGradientsEnabled = state.prefs.flowingGradientsEnabled && !state.prefs.expLowPowerGlass,
                gradientFlowSpeed = state.prefs.gradientFlowSpeed,
                appLanguage = appLanguage
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val widthClass = when {
                        maxWidth < 600.dp -> PlannerWidthClass.COMPACT
                        maxWidth < 840.dp -> PlannerWidthClass.MEDIUM
                        else -> PlannerWidthClass.EXPANDED
                    }
                    BehindSplash(showSplash, known = state.prefs.onboardingCompleted, splash = { AnimatedIntroSplash(onFinished = { showSplash = false }) }) {
                        when {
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
                                uiStyle = com.example.data.prefs.UiStyle.fromCode(state.prefs.uiStyleCode),
                                onSelectStyle = { controller.setUiStyle(it) },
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
                            else -> {
                                val quickPhase by controller.quickDataUpdatePhase.collectAsState()
                                LaunchedEffect(showSplash) {
                                    if (!showSplash) controller.runQuickDataUpdate(manual = false)
                                }
                                MainShellScreen(
                                    controller = controller,
                                    widthClass = widthClass,
                                    isBookPosture = false,
                                    desktopSignal = commandSignal
                                )
                                QuickDataUpdateStartupOverlay(
                                    phase = quickPhase,
                                    currentRevision = state.prefs.dataRevision,
                                    onDismiss = { controller.dismissQuickDataUpdate() },
                                    sduiTheme = remember(state.prefs.dataUpdateSduiJson) {
                                        com.example.service.DataUpdateCodec.decodeTheme(state.prefs.dataUpdateSduiJson)
                                    },
                                    useDefaultTheme = state.prefs.useDefaultUpdateScreen
                                )
                            }
                        }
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

        if (showMapWindow) {
            Window(
                onCloseRequest = { showMapWindow = false },
                state = mapWindowState,
                title = "${strings.toolsGames.mapTitle} — ${strings.appTitle}",
                icon = DesktopAppIcon.painter
            ) {
                window.minimumSize = Dimension(680, 520)
                FamilyTravelExpressiveTheme(
                    themeId = look.themeId,
                    isDark = look.isDarkMode,
                    oledBlack = state.prefs.oledBlack,
                    uiStyle = UiStyle.fromCode(state.prefs.uiStyleCode),
                    fontScale = look.fontScale,
                    flowingGradientsEnabled = state.prefs.flowingGradientsEnabled && !state.prefs.expLowPowerGlass,
                    gradientFlowSpeed = state.prefs.gradientFlowSpeed,
                    appLanguage = appLanguage
                ) {
                    AuroraFlowBackground {
                        InteractiveMapModal(
                            controller = controller,
                            onDismiss = { showMapWindow = false },
                            isDetachedWindow = true
                        )
                    }
                }
            }
        }

        if (showShioriWindow) {
            Window(
                onCloseRequest = { showShioriWindow = false },
                state = shioriWindowState,
                title = "${strings.modals.shioriStudioTitle} — ${strings.appTitle}",
                icon = DesktopAppIcon.painter
            ) {
                window.minimumSize = Dimension(720, 560)
                FamilyTravelExpressiveTheme(
                    themeId = look.themeId,
                    isDark = look.isDarkMode,
                    oledBlack = state.prefs.oledBlack,
                    uiStyle = UiStyle.fromCode(state.prefs.uiStyleCode),
                    fontScale = look.fontScale,
                    flowingGradientsEnabled = state.prefs.flowingGradientsEnabled && !state.prefs.expLowPowerGlass,
                    gradientFlowSpeed = state.prefs.gradientFlowSpeed,
                    appLanguage = appLanguage
                ) {
                    AuroraFlowBackground {
                        ShioriPrintStudioModal(
                            controller = controller,
                            initialAiMode = false,
                            onDismiss = { showShioriWindow = false },
                            isDetachedWindow = true
                        )
                    }
                }
            }
        }

        if (showChatWindow) {
            Window(
                onCloseRequest = { showChatWindow = false },
                state = chatWindowState,
                title = "${v70.checkInSectionTitle} — ${strings.appTitle}",
                icon = DesktopAppIcon.painter
            ) {
                window.minimumSize = Dimension(520, 520)
                FamilyTravelExpressiveTheme(
                    themeId = look.themeId,
                    isDark = look.isDarkMode,
                    oledBlack = state.prefs.oledBlack,
                    uiStyle = UiStyle.fromCode(state.prefs.uiStyleCode),
                    fontScale = look.fontScale,
                    flowingGradientsEnabled = state.prefs.flowingGradientsEnabled && !state.prefs.expLowPowerGlass,
                    gradientFlowSpeed = state.prefs.gradientFlowSpeed,
                    appLanguage = appLanguage
                ) {
                    AuroraFlowBackground {
                        DetachedFamilyChatWindowContent(controller = controller)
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
