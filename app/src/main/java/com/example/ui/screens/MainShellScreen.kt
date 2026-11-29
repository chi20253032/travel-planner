package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.AuroraFlowBackground
import com.example.core.designsystem.ClipboardUtils
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveDirectionalTabContent
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.designsystem.HapticUtils
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.rememberFlowingGradientBrush
import com.example.data.models.TravelPlan
import com.example.service.ExternalBrowserHelper
import com.example.service.ShioriServerService
import com.example.ui.viewmodel.SyncConflict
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
import com.example.ui.viewmodel.TravelViewModel
import kotlinx.coroutines.launch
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
            onOpenInApp = { safeTitle, safeUrl ->
                activeModal = ModalFeature.InAppBrowser(safeTitle, safeUrl)
            },
            onFeedback = { msg -> viewModel.showToast(msg) }
        )
    }

    val daysBadge = remember(state.activePlan?.startDateString) {
        runCatching {
            val s = state.activePlan?.startDateString.orEmpty()
            if (s.isNotBlank()) {
                val days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(s))
                when {
                    days > 0 -> "あと${days}日"
                    days == 0L -> "本日出発!"
                    else -> "思い出"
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
                        val weatherBadgeText = destWeather?.let { "${"%.0f".format(it.temperatureCelsius)}°C ${it.description}" }
                            ?: homeWeather?.let { "${"%.0f".format(it.temperatureCelsius)}°C ${it.description}" }
                            ?: userLocation.addressName.take(10)

                        DynamicLiquidTopIsland(
                            tripTitle = state.activePlan?.title ?: "旅行プラン未作成",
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
                                ClipboardUtils.copyText(context, "FAMコード", code)
                                viewModel.showToast("家族グループコード「$code」をコピーしました")
                            },
                            onToggleServer = {
                                if (serverRunning) ShioriServerService.stop(context) else ShioriServerService.start(context)
                            },
                            onOpenServerBrowser = {
                                if (serverUrl.isNotBlank()) openUrlRespectingPrefs("Webしおり", serverUrl)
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
                                                text = "${topConflict.updatedByName}さんの変更と未同期の編集が競合しました",
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        ExpressiveBadgeChip(
                                            text = "解決する",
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
                    title = { Text("同期競合の解決") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${conflict.updatedByName}さんが「${conflict.planTitle}」の新しい変更 (v${conflict.remoteVersion}) を同期しました。")
                            Text("未同期の編集箇所が競合しているため、適用方法を選択してください。", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(
                                onClick = {
                                    viewModel.resolveSyncConflictKeepLocal(conflict)
                                    activeConflictForDialog = null
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("conflict_keep_local")
                            ) {
                                Text("この端末の内容を残す（クラウドへ反映）")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.resolveSyncConflictDuplicate(conflict)
                                    activeConflictForDialog = null
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("conflict_duplicate")
                            ) {
                                Text("リモート版を別プランとして保存")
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
                            Text("リモート版を反映")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            viewModel.dismissSyncConflict(conflict)
                            activeConflictForDialog = null
                        }) {
                            Text("あとで決める")
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun DynamicLiquidTopIsland(
    tripTitle: String,
    weatherGlyph: String,
    weatherBadge: String,
    daysBadge: String?,
    famCode: String,
    syncStatusLabel: String,
    serverRunning: Boolean,
    serverUrl: String,
    hydrationMl: Int,
    hydrationTargetMl: Int,
    plans: List<TravelPlan>,
    activePlanId: Int,
    expanded: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isDark: Boolean,
    conflictCount: Int,
    readinessScore: Int,
    alertCount: Int,
    onOpenConflictDialog: () -> Unit,
    onOpenCommandPalette: () -> Unit,
    onToggleExpand: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSelectPlan: (Int) -> Unit,
    onSyncNow: () -> Unit,
    onCopyFamCode: (String) -> Unit,
    onToggleServer: () -> Unit,
    onOpenServerBrowser: () -> Unit,
    onHydrationBoost: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenShioriStudio: (Boolean) -> Unit,
    onOpenGuardian: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFamilyCollab: () -> Unit,
    onToggleDark: () -> Unit
) {
    val tokens = LocalLiquidGlassTokens.current
    val islandCorner by animateDpAsState(
        targetValue = if (expanded) 28.dp else 32.dp,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "island_corner"
    )
    val shape = RoundedCornerShape(islandCorner.coerceAtLeast(0.dp))
    val flowingBorder = rememberFlowingGradientBrush(
        colors = if (famCode.isNotBlank() || serverRunning) {
            tokens.accentGradient + tokens.glassBorderStart
        } else {
            listOf(tokens.glassBorderStart, tokens.glassBorderEnd, tokens.glassBorderStart)
        },
        spanPx = 560f,
        verticalRatio = 0.25f
    )

    val dotPulse = rememberInfiniteTransition(label = "island_dot_pulse")
    val dotScale by dotPulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "island_dot_scale"
    )

    // Using Surface(shadowElevation) cleanly matches the dynamic rounded shape without leaving rectangular shadow ghosts during AnimatedVisibility collapse
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        shape = shape,
        shadowElevation = if (expanded) 10.dp else 6.dp,
        color = tokens.glassContainerStrong,
        border = BorderStroke(
            width = if (expanded || famCode.isNotBlank()) 1.5.dp else 1.25.dp,
            brush = flowingBorder
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onToggleExpand)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("dynamic_island_toggle"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .graphicsLayer {
                                scaleX = dotScale
                                scaleY = dotScale
                            }
                            .clip(CircleShape)
                            .background(
                                when {
                                    conflictCount > 0 -> tokens.warningColor
                                    famCode.isNotBlank() -> tokens.successColor
                                    serverRunning -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.secondary
                                }
                            )
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = tripTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (daysBadge != null) {
                                Text(
                                    text = daysBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            CustomGlyphIcon(glyph = weatherGlyph, size = 14.dp)
                            Text(
                                text = weatherBadge,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (famCode.isNotBlank()) {
                                Text(
                                    text = famCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.successColor,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "アイランドを折りたたむ" else "アイランドを展開",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedVisibility(visible = canUndo || canRedo) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onUndo,
                                enabled = canUndo,
                                modifier = Modifier.size(48.dp).testTag("top_undo_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "元に戻す")
                            }
                            IconButton(
                                onClick = onRedo,
                                enabled = canRedo,
                                modifier = Modifier.size(48.dp).testTag("top_redo_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "やり直す")
                            }
                        }
                    }
                    IconButton(
                        onClick = onOpenCommandPalette,
                        modifier = Modifier.size(48.dp).testTag("top_command_palette_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "一括検索・コマンドパレット", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = { onOpenShioriStudio(false) },
                        modifier = Modifier.size(48.dp).testTag("top_shiori_studio_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = "しおり印刷・AI製本スタジオ", tint = MaterialTheme.colorScheme.secondary)
                    }
                    IconButton(
                        onClick = onOpenMap,
                        modifier = Modifier.size(48.dp).testTag("top_map_button")
                    ) {
                        Icon(Icons.Default.Map, contentDescription = "地図を開く", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = onOpenGuardian,
                        modifier = Modifier.size(48.dp).testTag("top_guardian_button")
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = "混雑時モード", tint = tokens.dangerColor)
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(48.dp).testTag("top_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "アプリ設定")
                    }
                    IconButton(
                        onClick = onOpenCatalog,
                        modifier = Modifier.size(48.dp).testTag("top_catalog_button")
                    ) {
                        Icon(Icons.Default.Apps, contentDescription = "全機能ハブを開く")
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    expandFrom = Alignment.Top,
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                ) + fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = shrinkVertically(
                    shrinkTowards = Alignment.Top,
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                ) + fadeOut(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CustomGlyphIcon(glyph = "avatar_family", size = 16.dp)
                                Text(
                                    text = syncStatusLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (famCode.isNotBlank()) tokens.successColor else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (famCode.isNotBlank()) {
                                Text(
                                    text = "グループコード: $famCode (タップでコピー)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { onCopyFamCode(famCode) }
                                )
                            }
                        }
                        if (conflictCount > 0) {
                            ExpressiveBadgeChip(
                                text = "競合 ${conflictCount}件",
                                color = tokens.warningColor,
                                glyph = "warn_amber",
                                selected = true,
                                onClick = onOpenConflictDialog
                            )
                        } else if (famCode.isNotBlank()) {
                            ExpressiveBadgeChip(
                                text = "今すぐ同期",
                                color = tokens.successColor,
                                glyph = "sync",
                                selected = true,
                                onClick = onSyncNow
                            )
                        } else {
                            ExpressiveBadgeChip(
                                text = "FAM設定へ",
                                glyph = "sync",
                                selected = true,
                                onClick = onOpenFamilyCollab
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CustomGlyphIcon(glyph = "water", size = 15.dp)
                                Text(
                                    text = "水分補給 ${hydrationMl} / ${hydrationTargetMl} ml",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            ExpressiveWaveProgressBar(
                                progress = (hydrationMl.toFloat() / hydrationTargetMl.coerceAtLeast(1)).coerceIn(0f, 1f),
                                height = 10.dp
                            )
                        }
                        ExpressiveBadgeChip("+200ml", color = Color(0xFF06B6D4), glyph = "water", onClick = onHydrationBoost)
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpressiveBadgeChip(
                            text = if (serverRunning) "Webサーバー停止" else "Webサーバー起動",
                            glyph = "globe",
                            color = if (serverRunning) tokens.warningColor else MaterialTheme.colorScheme.primary,
                            selected = serverRunning,
                            onClick = onToggleServer
                        )
                        if (serverRunning && serverUrl.isNotBlank()) {
                            ExpressiveBadgeChip(
                                text = "外部ブラウザで確認",
                                glyph = "globe",
                                color = tokens.successColor,
                                onClick = onOpenServerBrowser
                            )
                        }
                        ExpressiveBadgeChip(
                            text = "しおり印刷/PDF",
                            glyph = "printer",
                            color = MaterialTheme.colorScheme.primary,
                            selected = true,
                            onClick = { onOpenShioriStudio(false) }
                        )
                        ExpressiveBadgeChip(
                            text = "AIコードしおり",
                            glyph = "code_spark",
                            color = MaterialTheme.colorScheme.secondary,
                            onClick = { onOpenShioriStudio(true) }
                        )
                        ExpressiveBadgeChip(
                            text = if (isDark) "ライト切替" else "ダーク切替",
                            glyph = if (isDark) "weather_sun" else "moon_crescent",
                            onClick = onToggleDark
                        )
                        ExpressiveBadgeChip(
                            text = "準備度 ${readinessScore}%${if (alertCount > 0) " (要確認$alertCount)" else ""}",
                            glyph = "check_shield",
                            color = if (readinessScore >= 75) tokens.successColor else MaterialTheme.colorScheme.primary,
                            selected = true,
                            onClick = onOpenCommandPalette
                        )
                        ExpressiveBadgeChip(
                            text = "詳細設定",
                            glyph = "settings",
                            onClick = onOpenSettings
                        )
                    }

                    if (plans.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            plans.forEach { plan ->
                                ExpressiveBadgeChip(
                                    text = plan.title,
                                    glyph = "travel_plane",
                                    selected = plan.id == activePlanId,
                                    onClick = { onSelectPlan(plan.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LiquidGlassBottomDock(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    val tokens = LocalLiquidGlassTokens.current
    val shape = RoundedCornerShape(34.dp)
    val scroll = rememberScrollState()
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    val itemBounds = remember { mutableStateMapOf<MainTab, Pair<Int, Int>>() }

    LaunchedEffect(currentTab, viewportWidthPx) {
        val bounds = itemBounds[currentTab] ?: return@LaunchedEffect
        if (viewportWidthPx > 0) {
            val center = bounds.first + bounds.second / 2
            val targetScroll = (center - viewportWidthPx / 2).coerceIn(0, scroll.maxValue)
            if (kotlin.math.abs(scroll.value - targetScroll) > 2) {
                scroll.animateScrollTo(targetScroll)
            }
        }
    }

    val spatialIntSizeSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()
    val effectsFloatSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val dockBorderBrush = rememberFlowingGradientBrush(tokens.accentGradient + tokens.glassBorderStart, spanPx = 680f, verticalRatio = 0.1f)
    val activePillBrush = rememberFlowingGradientBrush(tokens.accentGradient, spanPx = 280f, verticalRatio = 0.2f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(16.dp, shape, ambientColor = tokens.accentGradient.first().copy(alpha = 0.28f)),
        shape = shape,
        color = tokens.glassContainerStrong,
        border = BorderStroke(width = 1.5.dp, brush = dockBorderBrush)
    ) {
        Row(
            modifier = Modifier
                .onSizeChanged { viewportWidthPx = it.width }
                .horizontalScroll(scroll)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (isPressed) 0.94f else 1f,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "dock_scale_${tab.route}"
                )
                val cornerRadius by animateDpAsState(
                    targetValue = when {
                        isPressed -> 12.dp
                        selected -> 26.dp
                        else -> 18.dp
                    },
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "dock_corner_${tab.route}"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "dock_tint_${tab.route}"
                )
                val activeAlpha by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = effectsFloatSpec,
                    label = "dock_bg_${tab.route}"
                )
                val pillShape = RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp))
                Box(
                    modifier = Modifier
                        .onGloballyPositioned { coords ->
                            itemBounds[tab] = coords.positionInParent().x.toInt() to coords.size.width
                        }
                        .heightIn(min = 50.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(pillShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f * (1f - activeAlpha)))
                        .then(
                            if (activeAlpha > 0.01f) {
                                Modifier.background(activePillBrush, alpha = activeAlpha)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) { onSelectTab(tab) }
                        .padding(horizontal = 13.dp, vertical = 8.dp)
                        .testTag("nav_tab_${tab.route}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                        AnimatedVisibility(
                            visible = selected,
                            enter = expandHorizontally(animationSpec = spatialIntSizeSpec) + fadeIn(animationSpec = effectsFloatSpec),
                            exit = shrinkHorizontally(animationSpec = spatialIntSizeSpec) + fadeOut(animationSpec = effectsFloatSpec)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = tab.shortLabel,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveNavigationRail(
    currentTab: MainTab,
    readinessScore: Int,
    onOpenCommandPalette: () -> Unit,
    onSelectTab: (MainTab) -> Unit
) {
    val tokens = LocalLiquidGlassTokens.current
    val railState = rememberWideNavigationRailState()
    val scope = rememberCoroutineScope()
    val isExpanded = railState.targetValue == WideNavigationRailValue.Expanded

    WideNavigationRail(
        state = railState,
        colors = WideNavigationRailDefaults.colors(
            containerColor = tokens.glassContainerStrong,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        header = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 6.dp)
            ) {
                IconButton(
                    onClick = {
                        scope.launch {
                            if (isExpanded) railState.collapse() else railState.expand()
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.AutoMirrored.Filled.MenuOpen else Icons.Default.Menu,
                        contentDescription = if (isExpanded) "メニューを閉じる" else "メニューを広げる"
                    )
                }
                IconButton(
                    onClick = onOpenCommandPalette,
                    modifier = Modifier.size(48.dp).testTag("rail_command_palette_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "スマート検索を開く",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                ExpressiveBadgeChip(
                    text = if (isExpanded) "準備度 ${readinessScore}%" else "${readinessScore}%",
                    color = if (readinessScore >= 75) tokens.successColor else MaterialTheme.colorScheme.primary,
                    selected = readinessScore >= 75
                )
            }
        },
        modifier = Modifier.padding(end = 4.dp)
    ) {
        MainTab.entries.forEach { tab ->
            WideNavigationRailItem(
                railExpanded = isExpanded,
                selected = tab == currentTab,
                onClick = { onSelectTab(tab) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.shortLabel, maxLines = 1) },
                modifier = Modifier.testTag("rail_tab_${tab.route}")
            )
        }
    }
}
