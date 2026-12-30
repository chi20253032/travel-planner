package com.example.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import com.example.core.uikit.FoldCard
import com.example.core.uikit.secondaryGlow
import com.example.core.uikit.Bursts
import com.example.core.uikit.OverPicture
import com.example.core.uikit.pureLiquid
import com.example.core.uikit.contentTop
import com.example.core.uikit.styledItem
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import com.example.core.platform.platformPlayHaptic
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.core.uikit.insetPanel
import com.example.core.designsystem.titleWeight
import com.example.core.designsystem.cardGap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.MotionScheme
import com.example.core.designsystem.LocalUiStyle
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.example.core.designsystem.styleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.core.uikit.StyledSurface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.AdaptiveBentoPair
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveActionChip
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveCircularWavyProgress
import com.example.core.designsystem.ExpressiveGlassDropdownItem
import com.example.core.designsystem.ExpressiveGlassDropdownMenu
import com.example.core.designsystem.ExpressiveGlassIconButton
import com.example.core.designsystem.ExpressiveGlassSwitch
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveLoadingPulse
import com.example.core.designsystem.ExpressiveQuickSearchBar
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.ExpressiveTripProgressStrip
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.TripHealthDiagnosticsCard
import com.example.core.uikit.rememberFlowingGradient
import com.example.core.uikit.safeGradientRoundedBorder
import com.example.core.i18n.AppStrings
import com.example.core.i18n.CatalogTranslationsB
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.V61Translations
import com.example.core.i18n.V70Translations
import com.example.core.i18n.localizeOsmCategory
import com.example.core.i18n.localizeReservationStatus
import com.example.core.i18n.localizeWishCategory
import com.example.core.i18n.weatherForCode
import com.example.core.platform.PlatformHeroBannerImage
import com.example.core.platform.PlatformKeepAndroidOpenBanner
import com.example.core.platform.PlatformLazyVerticalScrollbar
import com.example.core.platform.fmt
import com.example.core.platform.formatDecimal
import com.example.core.platform.platformClickableCursor
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformDaysBetweenIsoDate
import com.example.core.platform.platformIsPromotedLiveUpdatesSupported
import com.example.core.platform.platformOpenExternalUrl
import com.example.core.platform.platformOpenPromotedNotificationSettings
import com.example.domain.TripDay
import com.example.ui.features.WISH_CATEGORIES
import com.example.ui.features.WishEdit
import com.example.service.AppUpdateUiState
import com.example.service.ShizukuConnectionState
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.ModalFeature
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import com.example.data.catalog.TripTool
import com.example.data.prefs.AppPreferencesState
import com.example.ui.state.TravelUiState
import com.example.ui.state.TravelPlannerController

/** What decides whether the card about meals is there. */
private data class MealFacts(val tripMode: Boolean, val startedAtMs: Long, val log: String) {
    constructor(prefs: AppPreferencesState) : this(prefs.tripModeEnabled, prefs.mealStartedAtMs, prefs.mealLogJson)
}

/** What this screen shows of the whole state, each part on its own: a change of one leaves what shows the others alone. */
@Stable
private class HomeFacts(whole: TravelUiState) {
    var prefs by mutableStateOf(whole.prefs)
        private set
    var plans by mutableStateOf(whole.plans)
        private set
    var activePlan by mutableStateOf(whole.activePlan)
        private set
    var activeAccount by mutableStateOf(whole.activeAccount)
        private set
    var timeline by mutableStateOf(whole.timeline)
        private set
    var checklist by mutableStateOf(whole.checklist)
        private set
    var roomAllocations by mutableStateOf(whole.roomAllocations)
        private set
    var wishPlaces by mutableStateOf(whole.wishPlaces)
        private set
    var healthReport by mutableStateOf(whole.healthReport)
        private set

    var meals by mutableStateOf(MealFacts(whole.prefs))
        private set

    fun update(whole: TravelUiState) {
        meals = MealFacts(whole.prefs)
        prefs = whole.prefs
        plans = whole.plans
        activePlan = whole.activePlan
        activeAccount = whole.activeAccount
        timeline = whole.timeline
        checklist = whole.checklist
        roomAllocations = whole.roomAllocations
        wishPlaces = whole.wishPlaces
        healthReport = whole.healthReport
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    controller: TravelPlannerController,
    onNavigateTab: (MainTab) -> Unit,
    onOpenModal: (ModalFeature) -> Unit
) {
    val state = remember(controller) { HomeFacts(controller.uiState.value) }
    LaunchedEffect(controller) { controller.uiState.collect(state::update) }
    val homeWeather by controller.homeWeather.collectAsState()
    val destWeather by controller.destWeather.collectAsState()
    val tripForecast by controller.tripForecast.collectAsState()
    val currencyRates by controller.currencyRates.collectAsState()
    val nearbyPois by controller.nearbyPois.collectAsState()
    val isLoadingApis by controller.isLoadingApis.collectAsState()
    val liveNotif by controller.liveNotificationEnabled.collectAsState()
    val livePromoted by controller.liveUpdatePromoted.collectAsState()
    val activeFamilyGroup by controller.activeFamilyGroup.collectAsState()
    val syncStatusLabel by controller.syncStatusLabel.collectAsState()
    val appUpdateState by controller.appUpdateState.collectAsState()
    val obtainiumStatus by controller.obtainiumStatus.collectAsState()
    val shizukuState by controller.shizukuState.collectAsState()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current

    var newWishName by remember { mutableStateOf("") }
    var editingWish by remember { mutableStateOf<com.example.data.models.WishPlace?>(null) }
    editingWish?.let { WishEdit(it, controller) { editingWish = null } }
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    var newWishCat by remember { mutableStateOf("観光") }
    var jpyInput by remember { mutableStateOf("10000") }

    val activePlan = state.activePlan
    val clock = com.example.ui.features.rememberTripClock()
    val offline by controller.isOffline.collectAsState()
    val tripDay = remember(activePlan, state.timeline, clock) { TripDay.status(activePlan, state.timeline, clock.minutes) }
    val daysUntil = remember(activePlan?.startDateString, clock.dateIso) {
        platformDaysBetweenIsoDate(activePlan?.startDateString.orEmpty())
    }

    // Asked anew each minute, because two of these depend on the time.
    val mealsMatter = remember(state.meals, state.plans, clock) {
        state.meals.tripMode ||
        com.example.domain.MealGuard.isEating(state.meals.startedAtMs, com.example.core.platform.platformCurrentTimeMillis()) ||
        com.example.domain.TripAutoMode.ongoingTrip(state.plans, state.timeline) != null ||
        com.example.domain.MealGuard.decode(state.meals.log).isNotEmpty()
    }
    val checklistDone by remember(state) { derivedStateOf { state.checklist.count { it.isChecked } } }
    val checklistProgress by remember(state) { derivedStateOf { checklistDone.toFloat() / state.checklist.size.coerceAtLeast(1).toFloat() } }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val listState = rememberLazyListState()

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTop(), bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(cardGap(16.dp))
        ) {
            activeFamilyGroup?.let { grp ->
                item(key = "home_fam_banner") {
                    LiquidGlassCard(
                        cornerRadius = 26.dp,
                        strong = true,
                        glowAccent = secondaryGlow(),
                        modifier = styledItem(),
                        onClick = { onNavigateTab(MainTab.COLLAB_TOOLS) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CustomGlyphIcon(glyph = "sync", size = 22.dp)
                                Column {
                                    Text(strings.extra.homeFamSyncTitleFmt.fmt(grp.name), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(strings.extra.homeFamCodeSubFmt.fmt(grp.inviteCode, syncStatusLabel), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            ExpressiveBadgeChip(strings.extra.homeShareManageBtn, glyph = "globe", selected = true)
                        }
                    }
                }
            }

            if (!obtainiumStatus.isInstalled && appUpdateState is AppUpdateUiState.UpdateAvailable) {
                val updateAvail = appUpdateState as AppUpdateUiState.UpdateAvailable
                item(key = "home_auto_update_banner") {
                    LiquidGlassCard(
                        cornerRadius = 26.dp,
                        strong = true,
                        glowAccent = secondaryGlow(),
                        modifier = Modifier
                            .then(styledItem())
                            .testTag("home_auto_update_banner")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CustomGlyphIcon(glyph = "sparkles", size = 22.dp)
                                Column {
                                    Text(
                                        text = V61Translations.homeUpdateAvailableFmt(strings.language).fmt(updateAvail.release.tagName),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = V61Translations.homeUpdateActionHint(strings.language),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            ExpressiveActionChip(
                                text = if (shizukuState is ShizukuConnectionState.Connected) {
                                    strings.shizukuInstallUpdatePrefix
                                } else {
                                    V61Translations.downloadApkBrowserBtn(strings.language)
                                },
                                color = MaterialTheme.colorScheme.primary,
                                selected = true,
                                onClick = {
                                    if (shizukuState is ShizukuConnectionState.Connected) {
                                        controller.installAppUpdate(updateAvail.release)
                                    } else {
                                        val url = updateAvail.release.apkDownloadUrl.ifBlank { updateAvail.release.htmlUrl }
                                        platformOpenExternalUrl(url)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            if (offline) {
                item(key = "home_offline") {
                    LiquidGlassCard(cornerRadius = 24.dp, modifier = styledItem().testTag("offline_card")) {
                        ExpressiveSectionHeader(
                            title = com.example.core.i18n.said("いまは電波がありません"),
                            subtitle = com.example.core.i18n.said("予定・持ち物・お金・写真はそのまま使えます。直したことはスマホに残り、つながると自動で家族に届きます"),
                            emoji = "warn_amber"
                        )
                    }
                }
            }

            item(key = "home_trip_mode_live_banner") {
                com.example.ui.features.TripModeLiveBanner(
                    controller = controller,
                    onOpenControlCenter = { onNavigateTab(MainTab.COLLAB_TOOLS) },
                    modifier = styledItem()
                )
            }

            if (tripDay != null) {
                item(key = "home_trip_day") {
                    com.example.ui.features.TripDayCard(
                        controller = controller,
                        status = tripDay,
                        modifier = styledItem(),
                        onOpenModal = onOpenModal
                    )
                }
            }

            if (mealsMatter) {
                item(key = "home_meal_guard") {
                    com.example.ui.features.MealGuardCard(
                        controller = controller,
                        showPlanWarnings = false,
                        modifier = styledItem()
                    )
                }
            }

            // 1. Hero Flowing Banner Card
            item(key = "home_hero_card") {
                LiquidGlassCard(
                    cornerRadius = 34.dp,
                    strong = true,
                    glowAccent = true,
                    contentPadding = PaddingValues(0.dp),
                    modifier = styledItem()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            // Large letters need more of the picture.
                            .height(175.dp * (LocalDensity.current.fontScale * state.prefs.fontScale).coerceIn(1f, 2f))
                    ) { OverPicture({
                        PlatformHeroBannerImage(
                            contentDescription = strings.appTitle,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.15f),
                                            Color(0xFF0F172A).copy(alpha = 0.80f)
                                        )
                                    )
                                )
                        )
                    }) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(18.dp)
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val (countdownLabel, countdownGlyph) = when {
                                    daysUntil == null -> strings.extra.homeDaysAdjusting to "calendar"
                                    daysUntil > 0 -> strings.daysLeftTemplate.fmt(daysUntil.toInt()) to "capsule"
                                    daysUntil == 0L -> strings.departingToday to "sparkles"
                                    tripDay != null -> TripDay.dayLabel(tripDay.day, strings) to "sparkles"
                                    else -> strings.memoriesBadge to "camera"
                                }
                                ExpressiveBadgeChip(countdownLabel, glyph = countdownGlyph, color = Color.White, selected = false)
                                activePlan?.let {
                                    ExpressiveBadgeChip(strings.localizeReservationStatus(it.reservationStatus), glyph = "check_green", color = Color(0xFF34D399))
                                }
                                state.activeAccount?.let { acc ->
                                    ExpressiveActionChip(
                                        text = acc.username,
                                        glyph = acc.avatarEmoji,
                                        color = Color(0xFFA5B4FC),
                                        onClick = { onOpenModal(ModalFeature.ThemeSettings) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = activePlan?.title ?: strings.extra.homeEmptyPlanTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${activePlan?.destinations?.ifBlank { strings.services.defaultPlanUnset } ?: strings.services.defaultPlanUnset}  |  ${activePlan?.transport?.ifBlank { "-" } ?: "-"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    } }

                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.plans.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.plans.forEach { p ->
                                    ExpressiveBadgeChip(
                                        text = p.title,
                                        glyph = "travel_plane",
                                        selected = p.id == activePlan?.id,
                                        onClick = { controller.selectPlan(p.id) }
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = strings.extra.homeEmptyPlanHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        var blueprintMenuOpen by remember { mutableStateOf(false) }
                        val localizedBlueprints = remember(strings.language) {
                            CatalogTranslationsB.localizedTripBlueprints(strings.language)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (LocalUiStyle.current.m3e && !LocalUiStyle.current.liquid) {
                                    NewTripSplitButton(
                                        menuOpen = blueprintMenuOpen,
                                        onNewTrip = { onOpenModal(ModalFeature.TripEditor(isEditExisting = false)) },
                                        onToggleMenu = { blueprintMenuOpen = it }
                                    )
                                } else {
                                    StyledSurface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp),
                                        shape = styleShape(28.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        tonalElevation = 2.dp,
                                        shadowElevation = 2.dp,
                                        floating = LocalUiStyle.current.pureLiquid
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .platformClickableCursor()
                                                    .clickable { onOpenModal(ModalFeature.TripEditor(isEditExisting = false)) }
                                                    .padding(horizontal = 16.dp, vertical = 13.dp)
                                                    .testTag("home_new_trip_button"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(19.dp))
                                                Spacer(Modifier.width(7.dp))
                                                Text(
                                                    text = strings.extra.homeNewPlanBtn,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .width(1.dp)
                                                    .height(26.dp)
                                                    .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.28f))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(50.dp)
                                                    .platformClickableCursor()
                                                    .clickable { blueprintMenuOpen = !blueprintMenuOpen },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Default.ExpandMore,
                                                    contentDescription = strings.extra.homeFromTemplateBtn,
                                                    modifier = Modifier.graphicsLayer {
                                                        rotationZ = if (blueprintMenuOpen) 180f else 0f
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                ExpressiveGlassDropdownMenu(
                                    expanded = blueprintMenuOpen,
                                    onDismissRequest = { blueprintMenuOpen = false }
                                ) {
                                    localizedBlueprints.forEach { bp ->
                                        ExpressiveGlassDropdownItem(
                                            leadingIcon = { CustomGlyphIcon(glyph = bp.emoji, size = 18.dp) },
                                            text = { Text(bp.title) },
                                            onClick = {
                                                blueprintMenuOpen = false
                                                controller.createPlanFromBlueprint(bp)
                                            }
                                        )
                                    }
                                }
                            }
                            ExpressiveTonalButton(
                                text = if (activePlan != null) strings.extra.homeEditBtn else strings.extra.homeJoinFamBtn,
                                icon = if (activePlan != null) Icons.Default.Edit else Icons.Default.Sync,
                                onClick = {
                                    if (activePlan != null) {
                                        onOpenModal(ModalFeature.TripEditor(isEditExisting = true))
                                    } else {
                                        onNavigateTab(MainTab.COLLAB_TOOLS)
                                    }
                                },
                                modifier = Modifier.testTag("home_edit_trip_button")
                            )
                        }
                    }
                }
            }

            // 1.25 Universal Spotlight Search & Command Trigger
            item(key = "home_quick_search_bar") {
                ExpressiveQuickSearchBar(
                    placeholder = strings.searchPlaceholder,
                    badgeText = strings.searchBadge,
                    onClick = { onOpenModal(ModalFeature.CommandPalette) },
                    modifier = styledItem()
                )
            }

            if (activePlan != null) {
                item(key = "home_rooms") {
                    com.example.ui.features.RoomSummaryCard(
                        rooms = state.roomAllocations,
                        onOpen = { onOpenModal(ModalFeature.RoomManager) },
                        modifier = styledItem()
                    )
                }
            }

            // 1.35 v6.1 Expressive Trip Readiness & AI Quick-Fix Pulse Strip
            if (activePlan != null) {
                item(key = "home_v61_progress_strip") {
                    ExpressiveTripProgressStrip(
                        readinessScore = state.healthReport.readinessScore,
                        readinessGrade = state.healthReport.readinessGrade,
                        packingDone = checklistDone,
                        packingTotal = state.checklist.size,
                        alertCount = state.healthReport.alerts.size,
                        onAiOptimizeClick = {
                            controller.requestAiReadinessOptimization()
                            onNavigateTab(MainTab.AI_CONCIERGE)
                        },
                        modifier = styledItem()
                    )
                }

                // Before departure: what comes first. During the trip TripDayCard shows the day itself.
                val firstStop = state.timeline.firstOrNull()
                if (tripDay == null && (daysUntil == null || daysUntil > 0L) && firstStop != null) {
                    item(key = "home_v70_now_next") {
                        val v70 = remember(strings.language) { V70Translations.forLanguage(strings.language) }
                        LiquidGlassCard(
                            cornerRadius = 26.dp,
                            strong = true,
                            modifier = styledItem().testTag("home_now_next_card")
                        ) {
                            ExpressiveSectionHeader(title = v70.nowNextTitle, emoji = "compass")
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = v70.nowNextUpcomingFmt.fmt(firstStop.activity, firstStop.time),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }


            // 2. Live Progress + Open-Meteo Weather (Responsive 2-column Bento on Wide)
            item(key = "home_progress_weather_row") {
                val progressCard: @Composable (Modifier) -> Unit = { cardMod ->
                    LiquidGlassCard(cornerRadius = 28.dp, modifier = cardMod) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(contentAlignment = Alignment.Center) {
                                    ExpressiveCircularWavyProgress(
                                        progress = checklistProgress,
                                        size = 54.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "${(checklistProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = strings.home.liveProgressTitle,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        strings.itinerary.packingCompletedFmt.fmt(checklistDone, state.checklist.size) +
                                            if (liveNotif && livePromoted) " · ${strings.home.liveProgressOn}"
                                            else if (liveNotif) " · ${strings.home.liveProgressActiveSub}"
                                            else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (liveNotif && livePromoted) tokens.successColor else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            ExpressiveGlassSwitch(
                                checked = liveNotif,
                                onCheckedChange = { controller.toggleLiveNotification() },
                                modifier = Modifier.testTag("home_live_notif_switch")
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        ExpressiveWaveProgressBar(progress = checklistProgress)
                        if (liveNotif && platformIsPromotedLiveUpdatesSupported() && !livePromoted) {
                            Spacer(Modifier.height(8.dp))
                            ExpressiveActionChip(
                                text = strings.shizukuAndroid16PermOff,
                                glyph = "bolt",
                                color = tokens.warningColor,
                                onClick = { platformOpenPromotedNotificationSettings() },
                                modifier = Modifier.testTag("home_live_promote_settings_chip")
                            )
                        }
                    }
                }

                val weatherCard: @Composable (Modifier) -> Unit = { cardMod ->
                    LiquidGlassCard(cornerRadius = 28.dp, modifier = cardMod) {
                        val wSnap = destWeather
                        ExpressiveSectionHeader(
                            title = strings.home.weatherTitle,
                            subtitle = if (wSnap != null) {
                                strings.home.weatherUpdatedFmt.fmt(strings.weatherForCode(wSnap.weatherCode))
                            } else {
                                strings.extra.homeWeatherOfflineCacheHint
                            },
                            emoji = "weather_partly_cloudy"
                        ) {
                            ExpressiveGlassIconButton(onClick = { controller.refreshWeather() }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Refresh, contentDescription = strings.home.weatherRefreshBtn)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WeatherMiniTile(
                                label = "${strings.home.weatherHomePrefix} ${homeWeather?.locationName ?: (activePlan?.homeLocation?.ifBlank { strings.extra.modalMapCenterBtn } ?: strings.extra.modalMapCenterBtn)}",
                                glyph = homeWeather?.emoji ?: "weather_cloud",
                                temp = homeWeather?.let { "${it.temperatureCelsius.formatDecimal(1)}°C" } ?: "--°C",
                                detail = homeWeather?.let { w ->
                                    val desc = strings.weatherForCode(w.weatherCode)
                                    val metrics = strings.home.weatherPrecipFmt.fmt(
                                        w.precipitationProbPercent,
                                        "${w.maxTempCelsius.toInt()}°",
                                        "${w.minTempCelsius.toInt()}°"
                                    )
                                    val full = "$desc · $metrics"
                                    if (w.isFromCache) strings.extra.weatherCacheNoteFmt.fmt(full) else full
                                } ?: com.example.core.i18n.said("天気はまだ届いていません"),
                                modifier = Modifier.weight(1f)
                            )
                            WeatherMiniTile(
                                label = "${strings.home.weatherDestPrefix} ${destWeather?.locationName ?: (activePlan?.destinations?.ifBlank { strings.services.defaultPlanUnset } ?: strings.services.defaultPlanUnset)}",
                                glyph = destWeather?.emoji ?: "weather_partly_cloudy",
                                temp = destWeather?.let { "${it.temperatureCelsius.formatDecimal(1)}°C" } ?: "--°C",
                                detail = destWeather?.let { w ->
                                    val desc = strings.weatherForCode(w.weatherCode)
                                    val metrics = strings.home.weatherPrecipFmt.fmt(
                                        w.precipitationProbPercent,
                                        "${w.maxTempCelsius.toInt()}°",
                                        "${w.minTempCelsius.toInt()}°"
                                    )
                                    val full = "$desc · $metrics"
                                    if (w.isFromCache) strings.extra.weatherCacheNoteFmt.fmt(full) else full
                                } ?: com.example.core.i18n.said("天気はまだ届いていません"),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        activePlan?.let { plan ->
                            com.example.ui.features.TripWeatherStrip(plan, TripDay.length(plan, state.timeline), tripForecast, clock.dateIso, Modifier.padding(top = 12.dp),
                                state.checklist.map { it.name }) { it.forEach(controller::addChecklistItem) }
                        }
                    }
                }

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        progressCard(Modifier.weight(1f))
                        weatherCard(Modifier.weight(1.25f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        progressCard(Modifier.fillMaxWidth())
                        weatherCard(Modifier.fillMaxWidth())
                    }
                }
            }

            // 4. Quick Bento Grid + Custom Liquid Glass Floating Command Dock
            item(key = "home_tools_card") {
                LiquidGlassCard(cornerRadius = 30.dp, modifier = styledItem()) {
                    ExpressiveSectionHeader(
                        title = strings.extra.homeIntegratedToolsTitle,
                        subtitle = strings.home.quickActionsSubtitle,
                        emoji = "bolt"
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        val uiStyle = LocalUiStyle.current
                        val dockShape = styleShape(28.dp)
                        val dockBorder = if (LocalUiStyle.current.original) {
                            Modifier.safeGradientRoundedBorder(
                                brush = rememberFlowingGradient(
                                    colors = tokens.accentGradient.map { it.copy(alpha = if (uiStyle.liquid) 0.30f else if (tokens.isDark) 0.78f else 0.65f) },
                                    spanPx = 620f,
                                    verticalRatio = 0.22f
                                ),
                                cornerRadius = 28.dp,
                                strokeWidth = 1.35.dp
                            )
                        } else Modifier
                        StyledSurface(
                            modifier = dockBorder,
                            shape = dockShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            tonalElevation = 4.dp,
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ExpressiveGlassIconButton(
                                    onClick = { onOpenModal(ModalFeature.ShioriStudio(initialAiMode = false)) },
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = strings.home.tilePrintShioriTitle, tint = MaterialTheme.colorScheme.primary)
                                }
                                if (TripTool.TAXI.shown(state.prefs.enabledExtensions)) ExpressiveGlassIconButton(
                                    onClick = { onOpenModal(ModalFeature.TaxiDispatch) },
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.LocalTaxi, contentDescription = strings.home.tileTaxiTitle, tint = MaterialTheme.colorScheme.secondary)
                                }
                                ExpressiveGlassIconButton(
                                    onClick = { onOpenModal(ModalFeature.CrowdGuardian) },
                                    tint = tokens.dangerColor,
                                    modifier = Modifier.size(48.dp).testTag("home_open_guardian_btn")
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = strings.home.tileCrowdTitle, tint = tokens.dangerColor)
                                }
                                ExpressiveGlassIconButton(
                                    onClick = { onNavigateTab(MainTab.AI_CONCIERGE) },
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = strings.tabAiConcierge, tint = MaterialTheme.colorScheme.tertiary)
                                }
                                if (uiStyle.liquid) ExpressiveGlassIconButton(
                                    onClick = { onOpenModal(ModalFeature.InteractiveMap) },
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Map, contentDescription = strings.home.tileMapTitle)
                                } else Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(styleShape(18.dp))
                                        .background(Brush.linearGradient(tokens.accentGradient))
                                        .clickable { onOpenModal(ModalFeature.InteractiveMap) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Map, contentDescription = strings.home.tileMapTitle, tint = Color.White)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    ToolGrid(columns = if (isWide) 4 else 2) {
                        ToolButton(
                            text = strings.home.tileMapTitle,
                            icon = Icons.Default.Map,
                            onClick = { onOpenModal(ModalFeature.InteractiveMap) },
                            modifier = Modifier.testTag("home_open_map_btn")
                        )
                        if (TripTool.TAXI.shown(state.prefs.enabledExtensions)) ToolButton(
                            text = strings.home.tileTaxiTitle,
                            icon = Icons.Default.LocalTaxi,
                            onClick = { onOpenModal(ModalFeature.TaxiDispatch) }
                        )
                        ToolButton(
                            text = strings.home.tileCrowdTitle,
                            icon = Icons.Default.Shield,
                            tint = tokens.dangerColor,
                            onClick = { onOpenModal(ModalFeature.CrowdGuardian) }
                        )
                        if (TripTool.HUD.shown(state.prefs.enabledExtensions)) ToolButton(
                            text = strings.home.tileHudTitle,
                            icon = Icons.Default.DirectionsCar,
                            onClick = { onOpenModal(ModalFeature.DriverHud) }
                        )
                        if (TripTool.VR.shown(state.prefs.enabledExtensions)) ToolButton(
                            text = strings.home.tileVrTitle,
                            icon = Icons.Default.ViewInAr,
                            onClick = { onOpenModal(ModalFeature.VrPanorama) }
                        )
                        if (TripTool.WIKI.shown(state.prefs.enabledExtensions)) ToolButton(
                            text = strings.home.tileWikiTitle,
                            icon = Icons.Default.Headphones,
                            onClick = { onOpenModal(ModalFeature.WikipediaAudioGuide) }
                        )
                        if (TripTool.ASTRO.shown(state.prefs.enabledExtensions)) ToolButton(
                            text = strings.home.tileAstroTitle,
                            icon = Icons.Default.Public,
                            onClick = { onOpenModal(ModalFeature.TelemetryAstronomy) }
                        )
                        if (TripTool.GAMES.shown(state.prefs.enabledExtensions)) ToolButton(
                            text = strings.home.tileGamesTitle,
                            icon = Icons.Default.SportsEsports,
                            onClick = { onOpenModal(ModalFeature.MiniGamesHub) }
                        )
                    }
                }
            }

            // What is not needed every day waits below one card.
            item(key = "home_more") {
                FoldCard(
                    title = "ほかの機能",
                    names = "${strings.extra.homeShioriStudioTitle}・${strings.extra.homeBlueprintsTitle}・${strings.extra.homeOsmAndFxTitle}",
                    open = moreOpen,
                    modifier = styledItem().testTag("home_more"),
                    onToggle = { moreOpen = !moreOpen }
                )
            }
            if (moreOpen) {
                // 1.5 Flagship Shiori Print & AI-Coded Booklet Studio + Trip Health Diagnostics (Adaptive Bento)
                item(key = "home_shiori_studio_banner") {
                    AdaptiveBentoPair(
                        isWide = isWide,
                        firstWeight = 1f,
                        secondWeight = 1.15f,
                        first = { cardMod ->
                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                strong = true,
                                glowAccent = secondaryGlow(),
                                modifier = cardMod.then(styledItem())
                            ) {
                                ExpressiveSectionHeader(
                                    title = strings.extra.homeShioriStudioTitle,
                                    subtitle = strings.collab.shioriStudioCardSub,
                                    emoji = "printer"
                                ) {
                                    ExpressiveBadgeChip(
                                        text = strings.extra.homeShioriSavedFmt.fmt(state.prefs.savedShioriEditions.size),
                                        glyph = "book_open",
                                        selected = state.prefs.savedShioriEditions.isNotEmpty()
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ExpressiveGradientButton(
                                        text = strings.extra.homeShioriPrintBtn,
                                        icon = Icons.Default.Print,
                                        onClick = { onOpenModal(ModalFeature.ShioriStudio(initialAiMode = false)) },
                                        modifier = Modifier.weight(1f).testTag("home_open_shiori_studio_btn")
                                    )
                                    ExpressiveTonalButton(
                                        text = strings.extra.homeShioriAiCodeBtn,
                                        icon = Icons.Default.Code,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        onClick = { onOpenModal(ModalFeature.ShioriStudio(initialAiMode = true)) },
                                        modifier = Modifier.weight(1f).testTag("home_open_ai_shiori_btn")
                                    )
                                }
                            }
                        },
                        second = { cardMod ->
                            TripHealthDiagnosticsCard(
                                report = remember(state.healthReport, activePlan, state.timeline, clock) {
                                    state.healthReport.copy(nextEvent = TripDay.upcoming(activePlan, state.timeline, clock.minutes))
                                },
                                onAlertClick = { alert ->
                                    if (alert.targetTabRoute == "shiori_studio") {
                                        onOpenModal(ModalFeature.ShioriStudio(initialAiMode = false))
                                    } else {
                                        val tab = MainTab.entries.find { it.route == alert.targetTabRoute } ?: MainTab.HOME
                                        onNavigateTab(tab)
                                    }
                                },
                                onOpenItinerary = { onNavigateTab(MainTab.ITINERARY) },
                                modifier = cardMod.then(styledItem())
                            )
                        }
                    )
                }

                // 5. Blueprint Trip Templates
                item(key = "home_blueprints_card") {
                    val blueprints = remember(strings.language) {
                        CatalogTranslationsB.localizedTripBlueprints(strings.language)
                    }
                    LiquidGlassCard(cornerRadius = 28.dp, modifier = styledItem()) {
                        ExpressiveSectionHeader(
                            title = strings.extra.homeBlueprintsTitle,
                            subtitle = strings.itinerary.blueprintsTitle,
                            emoji = "map"
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            blueprints.forEach { bp ->
                                LiquidGlassCard(
                                    modifier = Modifier.width(236.dp),
                                    cornerRadius = 24.dp,
                                    strong = true,
                                    onClick = { controller.createPlanFromBlueprint(bp) }
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        CustomGlyphIcon(glyph = bp.emoji, size = 18.dp)
                                        Text(bp.daysLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(bp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2)
                                    Spacer(Modifier.height(4.dp))
                                    Text(bp.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                                    Spacer(Modifier.height(8.dp))
                                    ExpressiveBadgeChip(strings.extra.homeApplyBlueprintBtn, selected = true)
                                }
                            }
                        }
                    }
                }

                // 6. Live API Sync: Overpass Real POIs + Frankfurter Live Currency
                item(key = "home_live_api_card") {
                    LiquidGlassCard(cornerRadius = 28.dp, modifier = styledItem()) {
                        ExpressiveSectionHeader(
                            title = strings.extra.homeOsmAndFxTitle,
                            subtitle = com.example.core.i18n.said("本当にあるお店と、今日のレート"),
                            emoji = "globe"
                        )
                        Spacer(Modifier.height(10.dp))
                        if (isLoadingApis) {
                            ExpressiveLoadingPulse(strings.home.weatherSyncing)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ExpressiveTonalButton(
                                text = strings.itinerary.osmNearbyBtn,
                                icon = Icons.Default.Sync,
                                onClick = { controller.searchNearbyPois("all") }
                            )
                            ExpressiveTonalButton(
                                text = strings.home.weatherRefreshBtn,
                                icon = Icons.Default.Refresh,
                                onClick = { controller.refreshCurrencyRates() }
                            )
                        }

                        currencyRates?.let { rates ->
                            Spacer(Modifier.height(10.dp))
                            val jpy = jpyInput.toDoubleOrNull() ?: 10000.0
                            ExpressiveGlassTextField(
                                value = jpyInput,
                                onValueChange = { jpyInput = it.filter { ch -> ch.isDigit() }.take(12) },
                                label = { Text(strings.food.jpyAmountHint) },
                                singleLine = true,
                                shape = styleShape(20.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExpressiveBadgeChip("USD $${(jpy * rates.usdRate).formatDecimal(2)}", glyph = "currency")
                                ExpressiveBadgeChip("EUR €${(jpy * rates.eurRate).formatDecimal(2)}", glyph = "currency")
                                ExpressiveBadgeChip("KRW ₩${(jpy * rates.krwRate).formatDecimal(0)}", glyph = "currency")
                                ExpressiveBadgeChip("TWD ~NT$${(jpy * rates.twdRate).formatDecimal(0)}", glyph = "currency")
                            }
                        }

                        if (nearbyPois.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            nearbyPois.take(5).forEach { poi ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${poi.name} (${strings.localizeOsmCategory(poi.category)})", style = MaterialTheme.typography.titleSmall)
                                        Text((if (poi.metres >= 0) "${com.example.domain.NearbyPlaces.away(poi.metres)} · " else "") + poi.addressOrNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    ExpressiveActionChip(
                                        text = "+ ${strings.extra.homeAddPoiBtn}",
                                        onClick = {
                                            controller.addWishPlace(poi.name, "観光", activePlan?.destinations ?: "", 3, poi.addressOrNote)
                                            controller.showToast(strings.services.toastSpotSavedFmt.fmt(poi.name))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 7. Wish Places
            item(key = "home_wish_header") {
                LiquidGlassCard(cornerRadius = 28.dp, modifier = styledItem()) {
                    ExpressiveSectionHeader(
                        title = strings.home.wishTitle,
                        subtitle = strings.home.wishSubtitle,
                        emoji = "pin"
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveGlassTextField(
                            value = newWishName,
                            onValueChange = { newWishName = it },
                            label = { Text(strings.extra.homeAddSpotTitleHint) },
                            singleLine = true,
                            shape = styleShape(20.dp),
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveGradientButton(
                            text = strings.extra.homeAddPoiBtn,
                            onClick = {
                                if (newWishName.isNotBlank()) {
                                    controller.addWishPlace(newWishName, newWishCat, activePlan?.destinations ?: "", 3, "")
                                    newWishName = ""
                                } else {
                                    controller.showToast(strings.home.wishNameHint)
                                }
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val wishCategories = WISH_CATEGORIES
                    ExpressiveSegmentedGroup(
                        options = wishCategories.map { strings.localizeWishCategory(it) },
                        selectedIndex = wishCategories.indexOf(newWishCat).coerceAtLeast(0),
                        onSelect = { idx -> newWishCat = wishCategories[idx] },
                        scrollable = false
                    )
                }
            }

            if (state.wishPlaces.isNotEmpty()) {
                item(key = "home_wish_list") {
                    if (isWide) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.wishPlaces.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { wish ->
                                        WishPlaceCard(
                                            wish = wish,
                                            strings = strings,
                                            successColor = tokens.successColor,
                                            dangerColor = tokens.dangerColor,
                                            modifier = Modifier.weight(1f),
                                            onToggle = { controller.toggleWishVisited(wish) },
                                            onEdit = { editingWish = wish },
                                            onDelete = { controller.deleteWishPlace(wish) }
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.wishPlaces.forEach { wish ->
                                WishPlaceCard(
                                    wish = wish,
                                    strings = strings,
                                    successColor = tokens.successColor,
                                    dangerColor = tokens.dangerColor,
                                    modifier = Modifier.fillMaxWidth(),
                                    onToggle = { controller.toggleWishVisited(wish) },
                                    onEdit = { editingWish = wish },
                                            onDelete = { controller.deleteWishPlace(wish) }
                                )
                            }
                        }
                    }
                }
            }

            // 8. Keep Android Open Advocacy Banner
            item(key = "home_keep_android_open_banner") {
                PlatformKeepAndroidOpenBanner(
                    onShowToast = { controller.showToast(it) },
                    modifier = styledItem()
                )
            }
        }
        PlatformLazyVerticalScrollbar(
            state = listState,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

@Composable
private fun WishPlaceCard(
    wish: com.example.data.models.WishPlace,
    strings: AppStrings,
    successColor: Color,
    dangerColor: Color,
    modifier: Modifier,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    LiquidGlassCard(
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier,
        onClick = onToggle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = strings.home.wishToggleDesc,
                    tint = if (wish.isVisited) successColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("${wish.name} [${strings.localizeWishCategory(wish.category)}]", style = MaterialTheme.typography.titleSmall)
                    if (wish.note.isNotBlank()) {
                        Text(wish.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            ExpressiveGlassIconButton(onClick = onEdit, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp).testTag("wish_edit_${wish.id}")) {
                Icon(Icons.Default.Edit, contentDescription = strings.extra.homeEditBtn, tint = MaterialTheme.colorScheme.primary)
            }
            ExpressiveGlassIconButton(onClick = onDelete, bursts = Bursts.CARD, tint = dangerColor, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = strings.home.deleteDesc, tint = dangerColor)
            }
        }
    }
}

/** Buttons one after the other, or in Liquid Glass equal tiles, each row as high as its highest tile. */
@Composable
private fun ToolGrid(columns: Int, content: @Composable () -> Unit) {
    if (!LocalUiStyle.current.liquid) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) { content() }
        return
    }
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { tiles, constraints ->
        val gap = 10.dp.roundToPx()
        val width = (constraints.maxWidth - gap * (columns - 1)) / columns
        val rows = tiles.chunked(columns).map { row ->
            val height = row.maxOf { it.minIntrinsicHeight(width) }
            row.map { it.measure(Constraints(minWidth = width, maxWidth = width, minHeight = height)) }
        }
        val heights = rows.map { row -> row.maxOf { it.height } }
        layout(constraints.maxWidth, heights.sum() + gap * (rows.size - 1).coerceAtLeast(0)) {
            var y = 0
            rows.forEachIndexed { r, row ->
                row.forEachIndexed { c, tile -> tile.placeRelative(c * (width + gap), y) }
                y += heights[r] + gap
            }
        }
    }
}

/** A tool of the home screen: a button as wide as its name, or in Liquid Glass one tile of an even grid. */
@Composable
private fun ToolButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    if (!LocalUiStyle.current.liquid) {
        ExpressiveTonalButton(text = text, onClick = onClick, modifier = modifier, icon = icon, tint = tint)
        return
    }
    val scheme = MaterialTheme.colorScheme
    StyledSurface(
        onClick = {
            platformPlayHaptic("TICK")
            onClick()
        },
        modifier = modifier.heightIn(min = 60.dp).platformClickableCursor(),
        // Concentric with the 30dp card around it.
        shape = RoundedCornerShape(20.dp),
        nestsGlass = LocalUiStyle.current.pureLiquid,
        color = if (LocalUiStyle.current.pureLiquid) tint.copy(alpha = 0.10f) else if (tint == scheme.primary) scheme.surfaceContainerLowest else tint.copy(alpha = 0.14f).compositeOver(scheme.surfaceContainerLowest),
        contentColor = scheme.onSurface,
        role = Role.Button
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun WeatherMiniTile(
    label: String,
    glyph: String,
    temp: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .insetPanel(
                styleShape(22.dp),
                // Tinted glass, or the white clouds of the forecast would vanish on it.
                if (LocalUiStyle.current.liquid) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
            )
            .padding(12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            CustomGlyphIcon(glyph = glyph, size = 26.dp, contentDescription = detail)
            Spacer(Modifier.width(8.dp))
            Text(temp, style = MaterialTheme.typography.titleLarge, fontWeight = titleWeight())
        }
        Spacer(Modifier.height(2.dp))
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
    }
}

/** The official M3E split button: a blank plan, or one from a template. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NewTripSplitButton(menuOpen: Boolean, onNewTrip: () -> Unit, onToggleMenu: (Boolean) -> Unit) {
    val strings = LocalAppStrings.current
    // The guideline asks for the standard motion here, not the expressive one.
    val turn by animateFloatAsState(if (menuOpen) 180f else 0f, if (LocalUiStyle.current.pureLiquid) MaterialTheme.motionScheme.defaultSpatialSpec() else MotionScheme.standard().defaultSpatialSpec(), label = "split_turn")
    SplitButtonLayout(
        leadingButton = {
            SplitButtonDefaults.LeadingButton(
                onClick = onNewTrip,
                modifier = Modifier.platformClickableCursor().testTag("home_new_trip_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize))
                Spacer(Modifier.width(8.dp))
                Text(strings.extra.homeNewPlanBtn, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        trailingButton = {
            SplitButtonDefaults.TrailingButton(
                checked = menuOpen,
                onCheckedChange = onToggleMenu,
                modifier = Modifier.platformClickableCursor()
            ) {
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = strings.extra.homeFromTemplateBtn,
                    modifier = Modifier.size(SplitButtonDefaults.TrailingIconSize).graphicsLayer { rotationZ = turn }
                )
            }
        }
    )
}
