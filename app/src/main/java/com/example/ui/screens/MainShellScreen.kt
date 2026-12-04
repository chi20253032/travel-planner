package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.weatherForCode
import com.example.core.uikit.AuroraFlowBackground
import com.example.core.uikit.ClipboardUtils
import com.example.core.uikit.DynamicLiquidTopIsland
import com.example.core.uikit.ExpressiveBadgeChip
import com.example.core.uikit.ExpressiveDirectionalTabContent
import com.example.core.uikit.ExpressiveNavigationRail
import com.example.core.uikit.HapticUtils
import com.example.core.uikit.LiquidGlassBottomDock
import com.example.service.ExternalBrowserHelper
import com.example.service.ShioriServerService
import com.example.ui.features.BluetoothAndShareModal
import com.example.ui.features.CrowdGuardianModal
import com.example.ui.features.DriverHudModal
import com.example.ui.features.FeatureCatalogModal
import com.example.ui.features.GlobalCommandPaletteModal
import com.example.ui.features.InAppBrowserModal
import com.example.ui.features.InteractiveMapModal
import com.example.ui.features.MiniGamesHubModal
import com.example.ui.features.ShioriPrintStudioModal
import com.example.ui.features.TaxiDispatchModal
import com.example.ui.features.TelemetryAstronomyModal
import com.example.ui.features.ThemeSettingsModal
import com.example.ui.features.TripEditorModal
import com.example.ui.features.VrPanoramaModal
import com.example.ui.features.WikipediaAudioGuideModal
import com.example.ui.foldable.DevicePosture
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.ModalFeature
import com.example.ui.viewmodel.SyncConflict
import com.example.ui.viewmodel.TravelViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainShellScreen(
    viewModel: TravelViewModel,
    widthSizeClass: WindowWidthSizeClass,
    posture: DevicePosture
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val homeWeather by viewModel.homeWeather.collectAsStateWithLifecycle()
    val destWeather by viewModel.destWeather.collectAsStateWithLifecycle()
    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastEvent.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndoTimeline.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedoTimeline.collectAsStateWithLifecycle()
    val activeFamilyGroup by viewModel.activeFamilyGroup.collectAsStateWithLifecycle()
    val syncStatusLabel by viewModel.syncStatusLabel.collectAsStateWithLifecycle()
    val serverRunning by ShioriServerService.isServiceRunning.collectAsStateWithLifecycle()
    val serverUrl by ShioriServerService.serverUrl.collectAsStateWithLifecycle()
    val pendingConflicts by viewModel.pendingSyncConflicts.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var activeModal by remember { mutableStateOf<ModalFeature?>(null) }
    var activeConflictForDialog by remember { mutableStateOf<SyncConflict?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    LaunchedEffect(toastMsg) {
        toastMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeToast()
        }
    }

    BackHandler(enabled = activeModal != null || state.prefs.dynamicIslandExpanded || currentTab != MainTab.HOME) {
        when {
            activeModal != null -> activeModal = null
            state.prefs.dynamicIslandExpanded -> viewModel.setDynamicIslandExpanded(false)
            currentTab != MainTab.HOME -> currentTab = MainTab.HOME
        }
    }

    val useRail = widthSizeClass != WindowWidthSizeClass.Compact || posture == DevicePosture.BOOK

    val openUrlRespectingPrefs: (String, String) -> Unit = { title, url ->
        ExternalBrowserHelper.openUrl(
            context = context,
            title = title,
            url = url,
            prefs = state.prefs,
            language = strings.language,
            onOpenInApp = { safeTitle, safeUrl ->
                activeModal = ModalFeature.InAppBrowser(safeTitle, safeUrl)
            },
            onFeedback = { msg -> viewModel.showToast(msg) }
        )
    }

    val daysBadge = remember(state.activePlan?.startDateString, strings.language) {
        runCatching {
            val s = state.activePlan?.startDateString.orEmpty()
            if (s.isNotBlank()) {
                val days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(s))
                when {
                    days > 0 -> strings.daysLeftTemplate.format(days.toInt())
                    days == 0L -> strings.departingToday
                    else -> strings.memoriesBadge
                }
            } else null
        }.getOrNull()
    }

    AuroraFlowBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (useRail) 12.dp else 94.dp)
                )
            }
        ) { _ ->
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    ExpressiveNavigationRail(
                        currentTab = currentTab,
                        readinessScore = state.healthReport.readinessScore,
                        onOpenCommandPalette = {
                            HapticUtils.performClick(haptic)
                            activeModal = ModalFeature.CommandPalette
                        },
                        onSelectTab = {
                            HapticUtils.performClick(haptic)
                            currentTab = it
                        }
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                    ) {
                        val weatherGlyphKey = destWeather?.emoji ?: homeWeather?.emoji ?: "pin"
                        val weatherBadgeText = destWeather?.let { "${"%.0f".format(it.temperatureCelsius)}°C ${strings.weatherForCode(it.weatherCode)}" }
                            ?: homeWeather?.let { "${"%.0f".format(it.temperatureCelsius)}°C ${strings.weatherForCode(it.weatherCode)}" }
                            ?: userLocation.addressName.take(10)

                        DynamicLiquidTopIsland(
                            tripTitle = state.activePlan?.title ?: strings.tripNotCreated,
                            weatherGlyph = weatherGlyphKey,
                            weatherBadge = weatherBadgeText,
                            daysBadge = daysBadge,
                            famCode = activeFamilyGroup?.inviteCode ?: state.prefs.activeFamilyGroupCode,
                            syncStatusLabel = syncStatusLabel,
                            serverRunning = serverRunning,
                            serverUrl = serverUrl,
                            hydrationMl = state.prefs.hydrationMl,
                            hydrationTargetMl = state.prefs.hydrationTargetMl,
                            plans = state.plans,
                            activePlanId = state.activePlan?.id ?: -1,
                            expanded = state.prefs.dynamicIslandExpanded,
                            canUndo = canUndo,
                            canRedo = canRedo,
                            isDark = state.prefs.isDarkMode,
                            conflictCount = pendingConflicts.size,
                            readinessScore = state.healthReport.readinessScore,
                            alertCount = state.healthReport.alerts.size,
                            onOpenConflictDialog = { activeConflictForDialog = pendingConflicts.firstOrNull() },
                            onOpenCommandPalette = {
                                HapticUtils.performClick(haptic)
                                activeModal = ModalFeature.CommandPalette
                            },
                            onToggleExpand = {
                                HapticUtils.performClick(haptic)
                                viewModel.setDynamicIslandExpanded(!state.prefs.dynamicIslandExpanded)
                            },
                            onUndo = {
                                HapticUtils.performClick(haptic)
                                viewModel.undoTimeline()
                            },
                            onRedo = {
                                HapticUtils.performClick(haptic)
                                viewModel.redoTimeline()
                            },
                            onSelectPlan = { viewModel.selectPlan(it) },
                            onSyncNow = { viewModel.syncNow() },
                            onCopyFamCode = { code ->
                                ClipboardUtils.copyText(context, "FAM", code)
                                viewModel.showToast("FAM: $code")
                            },
                            onToggleServer = {
                                if (serverRunning) ShioriServerService.stop(context) else ShioriServerService.start(context)
                            },
                            onOpenServerBrowser = {
                                if (serverUrl.isNotBlank()) openUrlRespectingPrefs("Web Shiori", serverUrl)
                            },
                            onHydrationBoost = { viewModel.addHydration(200) },
                            onOpenMap = { activeModal = ModalFeature.InteractiveMap },
                            onOpenShioriStudio = { aiMode -> activeModal = ModalFeature.ShioriStudio(initialAiMode = aiMode) },
                            onOpenGuardian = { activeModal = ModalFeature.CrowdGuardian },
                            onOpenCatalog = { activeModal = ModalFeature.FeatureCatalog },
                            onOpenSettings = { activeModal = ModalFeature.ThemeSettings },
                            onOpenFamilyCollab = { currentTab = MainTab.COLLAB_TOOLS },
                            onToggleDark = { viewModel.setDarkMode(!state.prefs.isDarkMode) }
                        )

                        AnimatedVisibility(visible = pendingConflicts.isNotEmpty()) {
                            val topConflict = pendingConflicts.firstOrNull()
                            if (topConflict != null) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 4.dp)
                                        .testTag("sync_conflict_banner"),
                                    shape = RoundedCornerShape(18.dp),
                                    color = LocalLiquidGlassTokens.current.warningColor.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, LocalLiquidGlassTokens.current.warningColor.copy(alpha = 0.55f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CustomGlyphIcon(glyph = "sync", size = 18.dp)
                                            Text(
                                                text = strings.modals.conflictBannerFmt.format(topConflict.updatedByName),
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        ExpressiveBadgeChip(
                                            text = strings.modals.conflictResolveBtn,
                                            color = LocalLiquidGlassTokens.current.warningColor,
                                            selected = true,
                                            onClick = { activeConflictForDialog = topConflict },
                                            modifier = Modifier.testTag("resolve_conflict_button")
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            ExpressiveDirectionalTabContent(
                                targetState = currentTab,
                                indexOf = { it.ordinal },
                                label = "main_tab_transition"
                            ) { tab ->
                                val bottomClearance = if (useRail) 24.dp else 108.dp
                                val contentModifier = Modifier
                                    .widthIn(max = 960.dp)
                                    .fillMaxSize()
                                when (tab) {
                                    MainTab.HOME -> HomeDashboardScreen(
                                        modifier = contentModifier,
                                        bottomPadding = bottomClearance,
                                        viewModel = viewModel,
                                        onNavigateTab = { currentTab = it },
                                        onOpenModal = { activeModal = it }
                                    )
                                    MainTab.ITINERARY -> ItineraryScreen(
                                        modifier = contentModifier,
                                        bottomPadding = bottomClearance,
                                        viewModel = viewModel,
                                        onOpenModal = { activeModal = it }
                                    )
                                    MainTab.CARE -> CareAndSafetyScreen(
                                        modifier = contentModifier,
                                        bottomPadding = bottomClearance,
                                        viewModel = viewModel,
                                        onOpenModal = { activeModal = it }
                                    )
                                    MainTab.FOOD_GOODS -> FoodAndShoppingScreen(
                                        modifier = contentModifier,
                                        bottomPadding = bottomClearance,
                                        viewModel = viewModel,
                                        onOpenModal = { modal ->
                                            if (modal is ModalFeature.InAppBrowser) {
                                                openUrlRespectingPrefs(modal.title, modal.url)
                                            } else {
                                                activeModal = modal
                                            }
                                        }
                                    )
                                    MainTab.WALLET_LOG -> WalletAndMemoriesScreen(
                                        modifier = contentModifier,
                                        bottomPadding = bottomClearance,
                                        viewModel = viewModel
                                    )
                                    MainTab.COLLAB_TOOLS -> CollabAndToolsScreen(
                                        modifier = contentModifier,
                                        bottomPadding = bottomClearance,
                                        viewModel = viewModel,
                                        onOpenModal = { modal ->
                                            if (modal is ModalFeature.InAppBrowser) {
                                                openUrlRespectingPrefs(modal.title, modal.url)
                                            } else {
                                                activeModal = modal
                                            }
                                        }
                                    )
                                    MainTab.AI_CONCIERGE -> AiConciergeScreen(
                                        modifier = contentModifier,
                                        bottomPadding = bottomClearance,
                                        viewModel = viewModel,
                                        onOpenShioriStudio = { activeModal = ModalFeature.ShioriStudio(initialAiMode = true) }
                                    )
                                }
                            }
                        }
                    }

                    if (!useRail) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            LiquidGlassBottomDock(
                                currentTab = currentTab,
                                onSelectTab = {
                                    HapticUtils.performClick(haptic)
                                    currentTab = it
                                }
                            )
                        }
                    }
                }
            }

            activeModal?.let { modal ->
                when (modal) {
                    ModalFeature.InteractiveMap -> InteractiveMapModal(
                        viewModel = viewModel,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.TaxiDispatch -> TaxiDispatchModal(
                        viewModel = viewModel,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.CrowdGuardian -> CrowdGuardianModal(
                        viewModel = viewModel,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.VrPanorama -> VrPanoramaModal(
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.DriverHud -> DriverHudModal(
                        viewModel = viewModel,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.TelemetryAstronomy -> TelemetryAstronomyModal(
                        viewModel = viewModel,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.WikipediaAudioGuide -> WikipediaAudioGuideModal(
                        viewModel = viewModel,
                        onOpenBrowser = { title, url ->
                            openUrlRespectingPrefs(title, url)
                        },
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.BluetoothAndShare -> BluetoothAndShareModal(
                        viewModel = viewModel,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.MiniGamesHub -> MiniGamesHubModal(
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.FeatureCatalog -> FeatureCatalogModal(
                        onNavigateTab = {
                            currentTab = it
                            activeModal = null
                        },
                        onOpenModal = { next ->
                            if (next is ModalFeature.InAppBrowser) {
                                activeModal = null
                                openUrlRespectingPrefs(next.title, next.url)
                            } else {
                                activeModal = next
                            }
                        },
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.ThemeSettings -> ThemeSettingsModal(
                        viewModel = viewModel,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.CommandPalette -> GlobalCommandPaletteModal(
                        viewModel = viewModel,
                        onNavigateTab = { currentTab = it },
                        onOpenModal = { next -> activeModal = next },
                        onDismiss = { activeModal = null }
                    )
                    is ModalFeature.ShioriStudio -> ShioriPrintStudioModal(
                        viewModel = viewModel,
                        initialAiMode = modal.initialAiMode,
                        onDismiss = { activeModal = null }
                    )
                    is ModalFeature.TripEditor -> TripEditorModal(
                        viewModel = viewModel,
                        isEditExisting = modal.isEditExisting,
                        onDismiss = { activeModal = null }
                    )
                    is ModalFeature.InAppBrowser -> {
                        if (state.prefs.disableInAppBrowser || state.prefs.useDefaultExternalBrowser) {
                            LaunchedEffect(modal.url) {
                                openUrlRespectingPrefs(modal.title, modal.url)
                                activeModal = null
                            }
                        } else {
                            InAppBrowserModal(
                                title = modal.title,
                                url = modal.url,
                                onDismiss = { activeModal = null }
                            )
                        }
                    }
                }
            }

            activeConflictForDialog?.let { conflict ->
                AlertDialog(
                    onDismissRequest = {
                        viewModel.dismissSyncConflict(conflict)
                        activeConflictForDialog = null
                    },
                    title = { Text(strings.modals.conflictDialogTitle) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(strings.modals.conflictDialogBodyFmt.format(conflict.updatedByName, conflict.planTitle, conflict.remoteVersion))
                            Text(strings.modals.conflictDialogHint, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(
                                onClick = {
                                    viewModel.resolveSyncConflictKeepLocal(conflict)
                                    activeConflictForDialog = null
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("conflict_keep_local")
                            ) {
                                Text(strings.modals.conflictKeepLocalLong)
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.resolveSyncConflictDuplicate(conflict)
                                    activeConflictForDialog = null
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("conflict_duplicate")
                            ) {
                                Text(strings.modals.conflictDuplicateLong)
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.resolveSyncConflictApplyRemote(conflict)
                                activeConflictForDialog = null
                            },
                            modifier = Modifier.testTag("conflict_apply_remote")
                        ) {
                            Text(strings.modals.conflictApplyRemoteLong)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            viewModel.dismissSyncConflict(conflict)
                            activeConflictForDialog = null
                        }) {
                            Text(strings.modals.conflictDecideLater)
                        }
                    }
                )
            }
        }
    }
}
