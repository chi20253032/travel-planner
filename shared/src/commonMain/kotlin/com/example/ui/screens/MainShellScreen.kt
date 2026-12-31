package com.example.ui.screens

import com.example.ui.state.TravelUiState
import androidx.compose.runtime.Stable
import com.example.core.uikit.TabWay
import com.example.core.uikit.GlassSky
import com.example.core.uikit.LocalGlassSky
import com.example.core.uikit.LocalGlassLight
import com.example.core.uikit.LocalFlowingLight
import com.example.core.uikit.LocalFloatingLight
import com.example.core.uikit.rememberGlassSky
import com.example.data.prefs.WindowWeather
import com.example.core.uikit.LiquidOverscroll
import com.example.core.uikit.PulledDrop
import com.example.core.uikit.PullDrop
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import com.example.core.designsystem.LocalUiStyle
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import com.example.core.uikit.pureLiquid
import com.example.core.uikit.fadeAtEdges
import com.example.core.uikit.LocalContentTop
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import com.example.core.uikit.dissolveUnderBar
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import com.example.core.designsystem.styleShape
import com.example.core.uikit.LocalGlassPicture
import com.example.core.uikit.StyledVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import com.example.core.uikit.StyledSurface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.V70Translations
import com.example.core.i18n.weatherForCode
import com.example.core.platform.PlatformBackHandler
import com.example.core.platform.fmt
import com.example.core.platform.formatDecimal
import com.example.core.platform.platformCopyToClipboard
import com.example.core.platform.platformDaysBetweenIsoDate
import com.example.core.uikit.AuroraFlowBackground
import com.example.core.uikit.LocalTabTouched
import com.example.core.uikit.isPureGlass
import com.example.core.uikit.rememberReadyTab
import com.example.core.uikit.DynamicLiquidTopIsland
import com.example.core.uikit.ExpressiveActionChip
import com.example.core.uikit.ExpressiveConfirmDialog
import com.example.core.uikit.TabScreens
import com.example.core.uikit.ExpressiveGlassSnackbarHost
import com.example.core.uikit.ExpressiveGradientButton
import com.example.core.uikit.ExpressiveNavigationRail
import com.example.core.uikit.AppBottomNavigation
import com.example.core.uikit.GlassContentScope
import com.example.core.uikit.LocalOverlayHost
import com.example.core.uikit.UiActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.HapticUtils
import com.example.domain.asPlace
import com.example.domain.TripDay
import com.example.ui.features.rememberTripClock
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
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.ModalFeature
import com.example.ui.state.PlannerWidthClass
import com.example.ui.state.SyncConflictUi
import com.example.ui.state.TravelPlannerController

data class DesktopCommandSignal(
    val nonce: Int = 0,
    val targetTab: MainTab? = null,
    val targetModal: ModalFeature? = null,
    val dismissTopOverlay: Boolean = false
)

/** What the frame around all screens shows of the whole state, each part on its own: most changes leave all of it alone. */
@Stable
private class ShellFacts(whole: TravelUiState) {
    var activePlan by mutableStateOf(whole.activePlan)
        private set
    var plans by mutableStateOf(whole.plans)
        private set
    var timeline by mutableStateOf(whole.timeline)
        private set
    var picture by mutableStateOf(newest(whole))
        private set
    var readinessScore by mutableStateOf(whole.healthReport.readinessScore)
        private set
    var alertCount by mutableStateOf(whole.healthReport.alerts.size)
        private set
    var dynamicIslandExpanded by mutableStateOf(whole.prefs.dynamicIslandExpanded)
        private set
    var activeFamilyGroupCode by mutableStateOf(whole.prefs.activeFamilyGroupCode)
        private set
    var hydrationMl by mutableStateOf(whole.prefs.hydrationMl)
        private set
    var hydrationTargetMl by mutableStateOf(whole.prefs.hydrationTargetMl)
        private set
    var isDarkMode by mutableStateOf(whole.prefs.isDarkMode)
        private set
    var windowWeatherCode by mutableStateOf(whole.prefs.windowWeatherCode)
        private set
    var disableInAppBrowser by mutableStateOf(whole.prefs.disableInAppBrowser)
        private set
    var useDefaultExternalBrowser by mutableStateOf(whole.prefs.useDefaultExternalBrowser)
        private set

    fun update(whole: TravelUiState) {
        activePlan = whole.activePlan
        plans = whole.plans
        timeline = whole.timeline
        picture = newest(whole)
        readinessScore = whole.healthReport.readinessScore
        alertCount = whole.healthReport.alerts.size
        dynamicIslandExpanded = whole.prefs.dynamicIslandExpanded
        activeFamilyGroupCode = whole.prefs.activeFamilyGroupCode
        hydrationMl = whole.prefs.hydrationMl
        hydrationTargetMl = whole.prefs.hydrationTargetMl
        isDarkMode = whole.prefs.isDarkMode
        windowWeatherCode = whole.prefs.windowWeatherCode
        disableInAppBrowser = whole.prefs.disableInAppBrowser
        useDefaultExternalBrowser = whole.prefs.useDefaultExternalBrowser
    }

    private fun newest(whole: TravelUiState) = whole.photos.lastOrNull { it.travelId == whole.activePlan?.id }?.photoUri
}

@Composable
fun MainShellScreen(
    controller: TravelPlannerController,
    widthClass: PlannerWidthClass,
    isBookPosture: Boolean = false,
    desktopSignal: DesktopCommandSignal = DesktopCommandSignal(),
    startTab: MainTab = MainTab.HOME,
    /** Something to say above the bar at the bottom, or null. */
    notice: (@Composable () -> Unit)? = null
) {
    val facts = remember(controller) { ShellFacts(controller.uiState.value) }
    LaunchedEffect(controller, facts) { controller.uiState.collect { facts.update(it) } }
    val homeWeather by controller.homeWeather.collectAsState()
    val destWeather by controller.destWeather.collectAsState()
    val userLocation by controller.userLocation.collectAsState()
    val toastMsg by controller.toastEvent.collectAsState()
    val canUndo by controller.canUndoTimeline.collectAsState()
    val canRedo by controller.canRedoTimeline.collectAsState()
    val activeFamilyGroup by controller.activeFamilyGroup.collectAsState()
    val syncStatusLabel by controller.syncStatusLabel.collectAsState()
    val serverRunning by controller.isShioriServerRunning.collectAsState()
    val serverUrl by controller.shioriServerUrl.collectAsState()
    val pendingConflicts by controller.pendingSyncConflicts.collectAsState()
    val unreadFamilyAlertCount by controller.unreadFamilyAlertCount.collectAsState()
    val strings = LocalAppStrings.current
    val v70 = remember(strings.language) { V70Translations.forLanguage(strings.language) }
    val tokens = LocalLiquidGlassTokens.current

    var currentTab by rememberSaveable { mutableStateOf(startTab) }
    var activeModal by remember { mutableStateOf<ModalFeature?>(null) }
    var activeConflictForDialog by remember { mutableStateOf<SyncConflictUi?>(null) }

    SideEffect {
        UiActivity.featureOpen = activeModal != null || activeConflictForDialog != null
        UiActivity.tabRoute = currentTab.route
    }

    // Material fills the top bar once content has scrolled under it. Kept per tab, as each keeps its place.
    // Only whether it has scrolled is told on: how far changes with every frame, and would compose the screen anew.
    val scrolledBy = remember { HashMap<MainTab, Float>() }
    val scrolled = remember { mutableStateMapOf<MainTab, Boolean>() }
    val shownTab by rememberUpdatedState(currentTab)
    // The bar draws together while one reads on, and opens as soon as the finger turns back.
    var barSmall by remember { mutableStateOf(false) }
    LaunchedEffect(currentTab) { barSmall = false }
    val ready = rememberReadyTab(currentTab)
    val turn = with(LocalDensity.current) { 36.dp.toPx() }
    val scrollWatcher = remember(turn) {
        object : NestedScrollConnection {
            private var way = 0f

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Left over while pulling down means the top has been reached.
                if (way * consumed.y < 0f) way = 0f
                way += consumed.y
                if (way < -turn) barSmall = true else if (way > turn * 0.5f || available.y > 0f) barSmall = false
                val by = if (available.y > 0f) 0f else ((scrolledBy[shownTab] ?: 0f) + consumed.y).coerceAtMost(0f)
                scrolledBy[shownTab] = by
                if (scrolled[shownTab] != (by < -1f)) scrolled[shownTab] = by < -1f
                return Offset.Zero
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current

    val undoWord = com.example.core.i18n.said("元に戻す")
    LaunchedEffect(toastMsg) {
        toastMsg?.let { com.example.core.i18n.PlainErrors.plain(it, strings.language) }?.let {
            // A deleted row can be brought back for as long as the message is there.
            val gone = controller.deletedRow.value?.takeIf { row -> row.message == it }
            val answer = if (gone == null) snackbarHostState.showSnackbar(it)
            else snackbarHostState.showSnackbar(it, actionLabel = undoWord, duration = SnackbarDuration.Long)
            if (gone != null && answer == SnackbarResult.ActionPerformed) controller.bringBackDeleted()
            controller.consumeToast()
        }
    }

    val overlayHost = LocalOverlayHost.current
    LaunchedEffect(desktopSignal.nonce) {
        if (desktopSignal.nonce > 0) {
            when {
                desktopSignal.dismissTopOverlay -> {
                    when {
                        overlayHost?.dismissTop() == true -> Unit
                        activeConflictForDialog != null -> activeConflictForDialog = null
                        activeModal != null -> activeModal = null
                        facts.dynamicIslandExpanded -> controller.setDynamicIslandExpanded(false)
                    }
                }
                desktopSignal.targetTab != null -> {
                    activeModal = null
                    currentTab = desktopSignal.targetTab
                }
                desktopSignal.targetModal != null -> {
                    activeModal = desktopSignal.targetModal
                }
            }
        }
    }

    // A back swipe draws the whole screen together, until it is let go.
    val backPull = remember { Animatable(0f, 0.001f) }
    val backScope = rememberCoroutineScope()
    val pureGlass = LocalUiStyle.current.pureLiquid
    val tabWay = remember { arrayOf(TabWay.BAR) }
    SideEffect { tabWay[0] = TabWay.BAR }
    val followsBack = pureGlass && activeModal == null && !facts.dynamicIslandExpanded
    PlatformBackHandler(
        enabled = activeModal != null || facts.dynamicIslandExpanded || currentTab != MainTab.HOME,
        onProgress = if (!followsBack) null else { part ->
            backScope.launch { if (part == null) backPull.animateTo(0f, spring(0.55f, 260f, 0.001f)) else backPull.snapTo(part) }
        }
    ) {
        backScope.launch { backPull.animateTo(0f, spring(0.62f, 220f, 0.001f)) }
        when {
            activeModal != null -> activeModal = null
            facts.dynamicIslandExpanded -> controller.setDynamicIslandExpanded(false)
            currentTab != MainTab.HOME -> {
                tabWay[0] = TabWay.BACK
                currentTab = MainTab.HOME
            }
        }
    }

    val useRail = widthClass != PlannerWidthClass.COMPACT || isBookPosture

    val openUrlRespectingPrefs: (String, String) -> Unit = { title, url ->
        controller.openInRespectingBrowser(title, url) { safeTitle, safeUrl ->
            activeModal = ModalFeature.InAppBrowser(safeTitle, safeUrl)
        }
    }

    // The bar is 64dp high and floats 10dp above the system's own navigation.
    val barTop = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 74.dp
    // The light outside falls into the glass, from where it stands at this hour.
    val outside = destWeather ?: homeWeather
    val sky = rememberGlassSky(outside?.weatherCode, outside?.temperatureCelsius, WindowWeather.fromCode(facts.windowWeatherCode))
    val tilted = LocalGlassLight.current
    val flowing = LocalFlowingLight.current
    val skyLight = remember(tilted, sky) { { tilted() + sky.angle - GlassSky.NONE.angle } }
    val swinging = LocalFloatingLight.current
    val skySwing = remember(swinging, sky) { { swinging() + sky.angle - GlassSky.NONE.angle } }
    val skyFlow = remember(flowing, sky) { { flowing() + sky.angle - GlassSky.NONE.angle } }
    // The newest photo of this trip lies behind the glass.
    CompositionLocalProvider(LocalGlassPicture provides facts.picture, LocalTabTouched provides ready.touched, LocalGlassSky provides sky, LocalGlassLight provides skyLight, LocalFloatingLight provides skySwing, LocalFlowingLight provides skyFlow) { AuroraFlowBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    ExpressiveNavigationRail(
                        currentTab = currentTab,
                        readinessScore = facts.readinessScore,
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

                // Alone, Liquid Glass lets the content run on beneath the bar at the top as well.
                val glass = LocalUiStyle.current.pureLiquid
                val density = LocalDensity.current
                var topHeight by remember { mutableStateOf(76.dp) }
                val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val top: @Composable () -> Unit = {
                    Column {
                        val clock = rememberTripClock()
                        val daysBadge = remember(facts.activePlan, facts.timeline, clock.dateIso, strings.language) {
                            val s = facts.activePlan?.startDateString.orEmpty()
                            val days = platformDaysBetweenIsoDate(s)
                            if (days != null) {
                                when {
                                    days > 0 -> strings.daysLeftTemplate.fmt(days.toInt())
                                    days == 0L -> strings.departingToday
                                    else -> TripDay.current(facts.activePlan, facts.timeline)?.let { TripDay.dayLabel(it, strings) } ?: strings.memoriesBadge
                                }
                            } else {
                                null
                            }
                        }
                        // Until its weather is known the bar names the place of the trip, and not the weather at home as if it were that of the trip.
                        val place = facts.activePlan?.destinations.asPlace()
                        val weatherGlyphKey = destWeather?.emoji ?: homeWeather?.emoji?.takeIf { place.isEmpty() } ?: "pin"
                        val weatherBadgeText = destWeather?.let { "${it.temperatureCelsius.formatDecimal(0)}°C ${strings.weatherForCode(it.weatherCode)}" }
                            ?: place.ifEmpty { null }
                            ?: homeWeather?.let { "${it.temperatureCelsius.formatDecimal(0)}°C ${strings.weatherForCode(it.weatherCode)}" }
                            ?: userLocation.addressName.takeIf { userLocation.isLiveGps }.orEmpty()

                        DynamicLiquidTopIsland(
                            tripTitle = facts.activePlan?.title ?: strings.tripNotCreated,
                            weatherGlyph = weatherGlyphKey,
                            weatherBadge = weatherBadgeText,
                            daysBadge = daysBadge,
                            famCode = activeFamilyGroup?.inviteCode ?: facts.activeFamilyGroupCode,
                            syncStatusLabel = syncStatusLabel,
                            serverRunning = serverRunning,
                            serverUrl = serverUrl,
                            hydrationMl = { facts.hydrationMl },
                            hydrationTargetMl = facts.hydrationTargetMl,
                            plans = facts.plans,
                            activePlanId = facts.activePlan?.id ?: -1,
                            expanded = facts.dynamicIslandExpanded,
                            canUndo = canUndo,
                            canRedo = canRedo,
                            isDark = facts.isDarkMode,
                            conflictCount = pendingConflicts.size,
                            readinessScore = facts.readinessScore,
                            alertCount = facts.alertCount,
                            unreadFamilyAlertCount = unreadFamilyAlertCount,
                            onOpenConflictDialog = { activeConflictForDialog = pendingConflicts.firstOrNull() },
                            onOpenCommandPalette = {
                                HapticUtils.performClick(haptic)
                                activeModal = ModalFeature.CommandPalette
                            },
                            onToggleExpand = {
                                HapticUtils.performClick(haptic)
                                controller.setDynamicIslandExpanded(!facts.dynamicIslandExpanded)
                            },
                            onUndo = {
                                HapticUtils.performClick(haptic)
                                controller.undoTimeline()
                            },
                            onRedo = {
                                HapticUtils.performClick(haptic)
                                controller.redoTimeline()
                            },
                            onSelectPlan = { controller.selectPlan(it) },
                            onSyncNow = { controller.syncNow() },
                            onCopyFamCode = { code ->
                                platformCopyToClipboard("FAM", code)
                                controller.showToast("FAM: $code")
                            },
                            onToggleServer = { controller.toggleShioriServer() },
                            onOpenServerBrowser = {
                                if (serverUrl.isNotBlank()) openUrlRespectingPrefs("Web Shiori", com.example.service.web.WebDoor.onThisDevice(serverUrl))
                            },
                            onHydrationBoost = { controller.addHydration(200) },
                            onOpenMap = { activeModal = ModalFeature.InteractiveMap },
                            onOpenShioriStudio = { aiMode -> activeModal = ModalFeature.ShioriStudio(initialAiMode = aiMode) },
                            onOpenGuardian = { activeModal = ModalFeature.CrowdGuardian },
                            onOpenCatalog = { activeModal = ModalFeature.FeatureCatalog },
                            onOpenSettings = { activeModal = ModalFeature.ThemeSettings },
                            onOpenFamilyCollab = { currentTab = MainTab.COLLAB_TOOLS },
                            onToggleDark = { controller.setDarkMode(!facts.isDarkMode) },
                            scrolled = scrolled[currentTab] == true
                        )

                        StyledVisibility(visible = pendingConflicts.isNotEmpty()) {
                            val topConflict = pendingConflicts.firstOrNull()
                            if (topConflict != null) {
                                StyledSurface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 4.dp)
                                        .testTag("sync_conflict_banner"),
                                    shape = styleShape(18.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    border = BorderStroke(1.dp, tokens.warningColor.copy(alpha = 0.65f))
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
                                                text = strings.modals.conflictBannerFmt.fmt(topConflict.updatedByName),
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        ExpressiveActionChip(
                                            text = strings.modals.conflictResolveBtn,
                                            color = tokens.warningColor,
                                            selected = true,
                                            onClick = { activeConflictForDialog = topConflict },
                                            modifier = Modifier.testTag("resolve_conflict_button")
                                        )
                                    }
                                }
                            }
                        }

                    }
                }

                val fromTop = glass && isPureGlass()
                val refreshing by rememberUpdatedState(suspend {
                    controller.refreshWeather(strings.language)
                    if (activeFamilyGroup != null) {
                        controller.syncNow()
                        // It starts a moment later, and is done when it is no longer busy.
                        withTimeoutOrNull(600) { controller.isFamilySyncBusy.first { it } }
                        controller.isFamilySyncBusy.first { !it }
                    }
                    Unit
                })
                val dropScope = rememberCoroutineScope()
                val pullDrop = remember(density) { PullDrop(dropScope, density) { refreshing() } }
                val overscroll = remember(pullDrop) { LiquidOverscroll(dropScope, pullDrop) }
                GlassContentScope(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    bars = {
                        if (glass) PulledDrop(
                            pullDrop, statusBar + topHeight, MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.45f)
                        )
                        if (glass) Box(
                            Modifier.align(Alignment.TopCenter).statusBarsPadding().onSizeChanged {
                                // Unfolded, the bar lies over the content instead of pushing it down.
                                if (!facts.dynamicIslandExpanded) topHeight = with(density) { it.height.toDp() }
                            }
                        ) { top() }
                        if (!useRail) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                            ) {
                                AppBottomNavigation(
                                    currentTab = currentTab,
                                    onSelectTab = {
                                        HapticUtils.performClick(haptic)
                                        currentTab = it
                                    },
                                    small = barSmall,
                                    onGrow = { barSmall = false }
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                // Above the bar, however tall the system's own navigation is.
                                .navigationBarsPadding()
                                .padding(bottom = if (useRail) 12.dp else 76.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                notice?.invoke()
                                if (!fromTop) ExpressiveGlassSnackbarHost(hostState = snackbarHostState)
                            }
                        }
                        // In pure glass a message lets go of the bar above, and is drawn into it again.
                        if (fromTop) Box(Modifier.align(Alignment.TopCenter).padding(top = statusBar + topHeight)) {
                            ExpressiveGlassSnackbarHost(hostState = snackbarHostState)
                        }
                    }
                ) { recorded ->
                    Column(
                        modifier = recorded
                            .fillMaxSize()
                            .then(if (glass) Modifier else Modifier.statusBarsPadding())
                    ) {
                        if (!glass) top()

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .nestedScroll(scrollWatcher)
                                .then(
                                    if (!glass) Modifier else Modifier.graphicsLayer {
                                        val p = backPull.value
                                        scaleX = 1f - 0.16f * p
                                        scaleY = 1f - 0.12f * p
                                        translationY = 10.dp.toPx() * p
                                        shape = RoundedCornerShape(56.dp * p.coerceIn(0f, 1f))
                                        clip = p > 0.002f
                                    }
                                )
                                .then(
                                    if (glass) Modifier.fadeAtEdges(statusBar + 30.dp, if (useRail) 0.dp else barTop - 34.dp)
                                    else if (useRail) Modifier else Modifier.dissolveUnderBar(barTop)
                                ),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            CompositionLocalProvider(LocalContentTop provides if (glass) statusBar + topHeight else 0.dp, LocalOverscrollFactory provides if (glass) overscroll else LocalOverscrollFactory.current) { TabScreens(currentTab, ready.tab, { tabWay[0] }) { tab ->
                                val bottomClearance = if (useRail) 24.dp else (barTop + 18.dp).coerceAtLeast(108.dp)
                                val contentModifier = Modifier
                                    .widthIn(max = if (useRail) 1180.dp else 960.dp)
                                    .fillMaxSize()
                                when (tab) {
                                    MainTab.HOME -> HomeDashboardScreen(
                                        modifier = contentModifier,
                                        bottomPadding = bottomClearance,
                                        controller = controller,
                                        onNavigateTab = {
                                            tabWay[0] = TabWay.CARD
                                            currentTab = it
                                        },
                                        onOpenModal = { activeModal = it }
                                    )
                                    MainTab.ITINERARY -> ItineraryScreen(
                                        modifier = contentModifier,
                                        bottomPadding = bottomClearance,
                                        controller = controller,
                                        onOpenModal = { activeModal = it }
                                    )
                                    MainTab.CARE -> CareAndSafetyScreen(
                                        modifier = contentModifier,
                                        bottomPadding = bottomClearance,
                                        controller = controller,
                                        onOpenModal = { activeModal = it }
                                    )
                                    MainTab.FOOD_GOODS -> FoodAndShoppingScreen(
                                        modifier = contentModifier,
                                        bottomPadding = bottomClearance,
                                        controller = controller,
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
                                        controller = controller,
                                        onOpenModal = { activeModal = it }
                                    )
                                    MainTab.COLLAB_TOOLS -> CollabAndToolsScreen(
                                        modifier = contentModifier,
                                        bottomPadding = bottomClearance,
                                        controller = controller,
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
                                        controller = controller,
                                        onOpenShioriStudio = { activeModal = ModalFeature.ShioriStudio(initialAiMode = true) }
                                    )
                                }
                            } }
                        }
                    }
                }
            }

            activeModal?.let { modal ->
                when (modal) {
                    ModalFeature.InteractiveMap -> InteractiveMapModal(
                        controller = controller,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.TaxiDispatch -> TaxiDispatchModal(
                        controller = controller,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.CrowdGuardian -> CrowdGuardianModal(
                        controller = controller,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.VrPanorama -> VrPanoramaModal(
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.DriverHud -> DriverHudModal(
                        controller = controller,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.TelemetryAstronomy -> TelemetryAstronomyModal(
                        controller = controller,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.WikipediaAudioGuide -> WikipediaAudioGuideModal(
                        controller = controller,
                        onOpenBrowser = { title, url ->
                            openUrlRespectingPrefs(title, url)
                        },
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.BluetoothAndShare -> BluetoothAndShareModal(
                        controller = controller,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.MiniGamesHub -> MiniGamesHubModal(
                        controller = controller,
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
                        controller = controller,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.TodayMode, ModalFeature.DelayDay -> {
                        val state by controller.uiState.collectAsState()
                        val clock = rememberTripClock()
                        val status = remember(state.activePlan, state.timeline, clock) {
                            com.example.domain.TripDay.status(state.activePlan, state.timeline, clock.minutes)
                        }
                        when {
                            status == null -> LaunchedEffect(Unit) { activeModal = null }
                            modal == ModalFeature.TodayMode -> com.example.ui.features.TodayModeModal(
                                controller, status, onDelay = { activeModal = ModalFeature.DelayDay }, onDismiss = { activeModal = null }
                            )
                            else -> com.example.ui.features.DelayDayModal(controller, status, onDismiss = { activeModal = null })
                        }
                    }
                    ModalFeature.DeviceCheck -> com.example.ui.features.DeviceCheckModal(onDismiss = { activeModal = null })
                    ModalFeature.Bookings -> com.example.ui.features.BookingsModal(controller, onDismiss = { activeModal = null })
                    ModalFeature.EarlierTrip -> com.example.ui.features.EarlierTripModal(
                        controller, onNewTrip = { activeModal = ModalFeature.TripEditor(isEditExisting = false) }, onDismiss = { activeModal = null }
                    )
                    ModalFeature.TripRecap -> com.example.ui.features.TripRecapModal(controller, onDismiss = { activeModal = null })
                    ModalFeature.RoomManager -> com.example.ui.features.RoomManagerModal(
                        controller = controller,
                        onDismiss = { activeModal = null }
                    )
                    ModalFeature.CommandPalette -> GlobalCommandPaletteModal(
                        controller = controller,
                        onNavigateTab = { currentTab = it },
                        onOpenModal = { next -> activeModal = next },
                        onDismiss = { activeModal = null }
                    )
                    is ModalFeature.ShioriStudio -> ShioriPrintStudioModal(
                        controller = controller,
                        initialAiMode = modal.initialAiMode,
                        onDismiss = { activeModal = null }
                    )
                    is ModalFeature.TripEditor -> TripEditorModal(
                        controller = controller,
                        isEditExisting = modal.isEditExisting,
                        onFromEarlierTrip = { activeModal = ModalFeature.EarlierTrip },
                        onDismiss = { activeModal = null }
                    )
                    is ModalFeature.InAppBrowser -> {
                        if (facts.disableInAppBrowser || facts.useDefaultExternalBrowser) {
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
                ExpressiveConfirmDialog(
                    onDismissRequest = {
                        controller.dismissSyncConflict(conflict)
                        activeConflictForDialog = null
                    },
                    emoji = "sync",
                    accentColor = tokens.warningColor,
                    title = { Text(strings.modals.conflictDialogTitle) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(strings.modals.conflictDialogBodyFmt.fmt(conflict.updatedByName, conflict.planTitle, conflict.remoteVersion))
                            conflict.diff?.let { diff ->
                                Text(
                                    text = v70.conflictDiffFmt.fmt(
                                        diff.localTimelineCount,
                                        diff.localChecklistCount,
                                        diff.localExpenseCount,
                                        diff.remoteTimelineCount,
                                        diff.remoteChecklistCount,
                                        diff.remoteExpenseCount
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(strings.modals.conflictDialogHint, style = MaterialTheme.typography.bodySmall)
                            ExpressiveGradientButton(
                                text = v70.conflictMergeBothBtn,
                                onClick = {
                                    controller.resolveSyncConflictMergeBoth(conflict)
                                    activeConflictForDialog = null
                                },
                                modifier = Modifier.fillMaxWidth().testTag("conflict_merge_both")
                            )
                            ExpressiveTonalButton(
                                text = strings.modals.conflictKeepLocalLong,
                                onClick = {
                                    controller.resolveSyncConflictKeepLocal(conflict)
                                    activeConflictForDialog = null
                                },
                                modifier = Modifier.fillMaxWidth().testTag("conflict_keep_local")
                            )
                            ExpressiveTonalButton(
                                text = strings.modals.conflictDuplicateLong,
                                onClick = {
                                    controller.resolveSyncConflictDuplicate(conflict)
                                    activeConflictForDialog = null
                                },
                                modifier = Modifier.fillMaxWidth().testTag("conflict_duplicate")
                            )
                        }
                    },
                    confirmButton = {
                        ExpressiveGradientButton(
                            text = strings.modals.conflictApplyRemoteLong,
                            onClick = {
                                controller.resolveSyncConflictApplyRemote(conflict)
                                activeConflictForDialog = null
                            },
                            modifier = Modifier.testTag("conflict_apply_remote")
                        )
                    },
                    dismissButton = {
                        ExpressiveTonalButton(
                            text = strings.modals.conflictDecideLater,
                            onClick = {
                                controller.dismissSyncConflict(conflict)
                                activeConflictForDialog = null
                            }
                        )
                    }
                )
            }
        }
    } }
}
