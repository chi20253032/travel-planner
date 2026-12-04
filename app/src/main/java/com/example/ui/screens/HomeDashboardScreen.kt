package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.AdaptiveBentoPair
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.ExpressiveBadgeChip
import com.example.core.designsystem.ExpressiveCircularWavyProgress
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveLoadingPulse
import com.example.core.designsystem.ExpressiveQuickSearchBar
import com.example.core.designsystem.ExpressiveSectionHeader
import com.example.core.designsystem.ExpressiveSegmentedGroup
import com.example.core.designsystem.ExpressiveStatPill
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.ExpressiveTripProgressStrip
import com.example.core.designsystem.ExpressiveWaveProgressBar
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.TripHealthDiagnosticsCard
import com.example.data.catalog.TravelCatalogs
import androidx.compose.ui.platform.LocalContext
import com.example.core.i18n.AppStrings
import com.example.core.i18n.CatalogTranslationsB
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.localizeOsmCategory
import com.example.core.i18n.localizeReservationStatus
import com.example.core.i18n.localizeWishCategory
import com.example.core.i18n.weatherForCode
import android.content.Intent
import android.net.Uri
import com.example.core.i18n.V61Translations
import com.example.service.AppUpdateUiState
import com.example.service.LiveUpdatesManager
import com.example.service.ShizukuConnectionState
import com.example.ui.features.KeepAndroidOpenBanner
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.ModalFeature
import com.example.ui.viewmodel.TravelViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp,
    viewModel: TravelViewModel,
    onNavigateTab: (MainTab) -> Unit,
    onOpenModal: (ModalFeature) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val homeWeather by viewModel.homeWeather.collectAsStateWithLifecycle()
    val destWeather by viewModel.destWeather.collectAsStateWithLifecycle()
    val currencyRates by viewModel.currencyRates.collectAsStateWithLifecycle()
    val nearbyPois by viewModel.nearbyPois.collectAsStateWithLifecycle()
    val isLoadingApis by viewModel.isLoadingApis.collectAsStateWithLifecycle()
    val liveNotif by viewModel.liveNotificationEnabled.collectAsStateWithLifecycle()
    val livePromoted by viewModel.liveUpdatePromoted.collectAsStateWithLifecycle()
    val activeFamilyGroup by viewModel.activeFamilyGroup.collectAsStateWithLifecycle()
    val syncStatusLabel by viewModel.syncStatusLabel.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val obtainiumStatus by viewModel.obtainiumStatus.collectAsStateWithLifecycle()
    val shizukuState by viewModel.shizukuState.collectAsStateWithLifecycle()
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var newWishName by remember { mutableStateOf("") }
    var newWishCat by remember { mutableStateOf("観光") }
    var jpyInput by remember { mutableStateOf("10000") }

    val activePlan = state.activePlan
    val daysUntil = remember(activePlan?.startDateString) {
        val dateStr = activePlan?.startDateString
        runCatching {
            if (!dateStr.isNullOrBlank()) {
                ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(dateStr))
            } else null
        }.getOrNull()
    }

    val checklistTotal = state.checklist.size.coerceAtLeast(1)
    val checklistDone = state.checklist.count { it.isChecked }
    val checklistProgress = checklistDone.toFloat() / checklistTotal.toFloat()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            activeFamilyGroup?.let { grp ->
                item(key = "home_fam_banner") {
                    LiquidGlassCard(
                        cornerRadius = 26.dp,
                        strong = true,
                        glowAccent = true,
                        modifier = Modifier.animateItem(),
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
                                    Text(strings.extra.homeFamSyncTitleFmt.format(grp.name), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(strings.extra.homeFamCodeSubFmt.format(grp.inviteCode, syncStatusLabel), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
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
                        glowAccent = true,
                        modifier = Modifier
                            .animateItem()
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
                                        text = V61Translations.homeUpdateAvailableFmt(strings.language).format(updateAvail.release.tagName),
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
                            ExpressiveBadgeChip(
                                text = if (shizukuState is ShizukuConnectionState.Connected) {
                                    strings.shizukuInstallUpdatePrefix
                                } else {
                                    V61Translations.downloadApkBrowserBtn(strings.language)
                                },
                                color = MaterialTheme.colorScheme.primary,
                                selected = true,
                                onClick = {
                                    if (shizukuState is ShizukuConnectionState.Connected) {
                                        viewModel.installAppUpdateViaShizuku(updateAvail.release)
                                    } else {
                                        val url = updateAvail.release.apkDownloadUrl.ifBlank { updateAvail.release.htmlUrl }
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 1. Hero Flowing Banner Card
            item(key = "home_hero_card") {
                LiquidGlassCard(
                    cornerRadius = 34.dp,
                    strong = true,
                    glowAccent = true,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.animateItem()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_travel_banner),
                            contentDescription = strings.appTitle,
                            contentScale = ContentScale.Crop,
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
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(18.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val (countdownLabel, countdownGlyph) = when {
                                    daysUntil == null -> strings.extra.homeDaysAdjusting to "calendar"
                                    daysUntil > 0 -> strings.daysLeftTemplate.format(daysUntil.toInt()) to "capsule"
                                    daysUntil == 0L -> strings.departingToday to "sparkles"
                                    else -> strings.memoriesBadge to "camera"
                                }
                                ExpressiveBadgeChip(countdownLabel, glyph = countdownGlyph, color = Color.White, selected = false)
                                activePlan?.let {
                                    ExpressiveBadgeChip(strings.localizeReservationStatus(it.reservationStatus), glyph = "check_green", color = Color(0xFF34D399))
                                }
                                state.activeAccount?.let { acc ->
                                    ExpressiveBadgeChip(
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
                    }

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
                                        onClick = { viewModel.selectPlan(p.id) }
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
                                val splitBrush = Brush.horizontalGradient(tokens.accentGradient)
                                Surface(
                                    shape = RoundedCornerShape(26.dp),
                                    color = Color.Transparent,
                                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.42f)),
                                    shadowElevation = 6.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .background(splitBrush),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onOpenModal(ModalFeature.TripEditor(isEditExisting = false)) }
                                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                                .testTag("home_new_trip_button"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = strings.extra.homeNewPlanBtn,
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .height(24.dp)
                                                .background(Color.White.copy(alpha = 0.35f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clickable { blueprintMenuOpen = !blueprintMenuOpen },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.ExpandMore,
                                                contentDescription = strings.extra.homeFromTemplateBtn,
                                                tint = Color.White,
                                                modifier = Modifier.graphicsLayer {
                                                    rotationZ = if (blueprintMenuOpen) 180f else 0f
                                                }
                                            )
                                        }
                                    }
                                }
                                DropdownMenu(
                                    expanded = blueprintMenuOpen,
                                    onDismissRequest = { blueprintMenuOpen = false }
                                ) {
                                    localizedBlueprints.forEach { bp ->
                                        DropdownMenuItem(
                                            leadingIcon = { CustomGlyphIcon(glyph = bp.emoji, size = 18.dp) },
                                            text = { Text(bp.title) },
                                            onClick = {
                                                blueprintMenuOpen = false
                                                viewModel.createPlanFromBlueprint(bp)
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
                    modifier = Modifier.animateItem()
                )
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
                            viewModel.requestAiReadinessOptimization()
                            onNavigateTab(MainTab.AI_CONCIERGE)
                        },
                        modifier = Modifier.animateItem()
                    )
                }
            }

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
                            glowAccent = true,
                            modifier = cardMod.animateItem()
                        ) {
                            ExpressiveSectionHeader(
                                title = strings.extra.homeShioriStudioTitle,
                                subtitle = strings.collab.shioriStudioCardSub,
                                emoji = "printer"
                            ) {
                                ExpressiveBadgeChip(
                                    text = strings.extra.homeShioriSavedFmt.format(state.prefs.savedShioriEditions.size),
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
                            report = state.healthReport,
                            onAlertClick = { alert ->
                                if (alert.targetTabRoute == "shiori_studio") {
                                    onOpenModal(ModalFeature.ShioriStudio(initialAiMode = false))
                                } else {
                                    val tab = MainTab.entries.find { it.route == alert.targetTabRoute } ?: MainTab.HOME
                                    onNavigateTab(tab)
                                }
                            },
                            onOpenItinerary = { onNavigateTab(MainTab.ITINERARY) },
                            modifier = cardMod.animateItem()
                        )
                    }
                )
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
                                        strings.itinerary.packingCompletedFmt.format(checklistDone, state.checklist.size) +
                                            if (liveNotif && livePromoted) " · ${strings.home.liveProgressOn}"
                                            else if (liveNotif) " · ${strings.home.liveProgressActiveSub}"
                                            else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (liveNotif && livePromoted) tokens.successColor else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = liveNotif,
                                onCheckedChange = { viewModel.toggleLiveNotification() },
                                modifier = Modifier.testTag("home_live_notif_switch")
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        ExpressiveWaveProgressBar(progress = checklistProgress)
                        if (liveNotif && LiveUpdatesManager.isAndroid16LiveUpdatesSupported() && !livePromoted) {
                            Spacer(Modifier.height(8.dp))
                            ExpressiveBadgeChip(
                                text = strings.shizukuAndroid16PermOff,
                                glyph = "bolt",
                                color = tokens.warningColor,
                                onClick = { LiveUpdatesManager.openPromotedNotificationSettings(context) },
                                modifier = Modifier.testTag("home_live_promote_settings_chip")
                            )
                        }
                    }
                }

                val weatherCard: @Composable (Modifier) -> Unit = { cardMod ->
                    LiquidGlassCard(cornerRadius = 28.dp, modifier = cardMod) {
                        ExpressiveSectionHeader(
                            title = strings.home.weatherTitle,
                            subtitle = if (destWeather != null) {
                                strings.home.weatherUpdatedFmt.format(strings.weatherForCode(destWeather!!.weatherCode))
                            } else {
                                strings.extra.homeWeatherOfflineCacheHint
                            },
                            emoji = "weather_partly_cloudy"
                        ) {
                            IconButton(onClick = { viewModel.refreshWeather() }, modifier = Modifier.size(48.dp)) {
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
                                temp = homeWeather?.let { "${"%.1f".format(it.temperatureCelsius)}°C" } ?: "--°C",
                                detail = homeWeather?.let { w ->
                                    val desc = strings.weatherForCode(w.weatherCode)
                                    val metrics = strings.home.weatherPrecipFmt.format(
                                        w.precipitationProbPercent,
                                        "${w.maxTempCelsius.toInt()}°",
                                        "${w.minTempCelsius.toInt()}°"
                                    )
                                    val full = "$desc · $metrics"
                                    if (w.isFromCache) strings.extra.weatherCacheNoteFmt.format(full) else full
                                } ?: strings.extra.homeWeatherOfflineCacheHint,
                                modifier = Modifier.weight(1f)
                            )
                            WeatherMiniTile(
                                label = "${strings.home.weatherDestPrefix} ${destWeather?.locationName ?: (activePlan?.destinations?.ifBlank { strings.services.defaultPlanUnset } ?: strings.services.defaultPlanUnset)}",
                                glyph = destWeather?.emoji ?: "weather_partly_cloudy",
                                temp = destWeather?.let { "${"%.1f".format(it.temperatureCelsius)}°C" } ?: "--°C",
                                detail = destWeather?.let { w ->
                                    val desc = strings.weatherForCode(w.weatherCode)
                                    val metrics = strings.home.weatherPrecipFmt.format(
                                        w.precipitationProbPercent,
                                        "${w.maxTempCelsius.toInt()}°",
                                        "${w.minTempCelsius.toInt()}°"
                                    )
                                    val full = "$desc · $metrics"
                                    if (w.isFromCache) strings.extra.weatherCacheNoteFmt.format(full) else full
                                } ?: strings.extra.homeWeatherOfflineCacheHint,
                                modifier = Modifier.weight(1f)
                            )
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

            // 4. Quick Bento Grid + M3E FloatingToolbar into Genuine Real Tools
            item(key = "home_tools_card") {
                LiquidGlassCard(cornerRadius = 30.dp, modifier = Modifier.animateItem()) {
                    ExpressiveSectionHeader(
                        title = strings.extra.homeIntegratedToolsTitle,
                        subtitle = strings.home.quickActionsSubtitle,
                        emoji = "bolt"
                    )
                    Spacer(Modifier.height(10.dp))
                    // Pure Custom Liquid Glass Floating Command Dock
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = tokens.glassContainerStrong,
                            shadowElevation = 8.dp,
                            border = BorderStroke(
                                1.3.dp,
                                Brush.horizontalGradient(listOf(tokens.glassBorderStart, tokens.accentGradient.first().copy(alpha = 0.5f), tokens.glassBorderEnd))
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = { onOpenModal(ModalFeature.ShioriStudio(initialAiMode = false)) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = strings.home.tilePrintShioriTitle, tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(
                                    onClick = { onOpenModal(ModalFeature.TaxiDispatch) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.LocalTaxi, contentDescription = strings.home.tileTaxiTitle, tint = MaterialTheme.colorScheme.secondary)
                                }
                                IconButton(
                                    onClick = { onOpenModal(ModalFeature.CrowdGuardian) },
                                    modifier = Modifier.size(48.dp).testTag("home_open_guardian_btn")
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = strings.home.tileCrowdTitle, tint = tokens.dangerColor)
                                }
                                IconButton(
                                    onClick = { onNavigateTab(MainTab.AI_CONCIERGE) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = strings.tabAiConcierge, tint = MaterialTheme.colorScheme.tertiary)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(18.dp))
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
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExpressiveTonalButton(
                            text = strings.home.tileMapTitle,
                            icon = Icons.Default.Map,
                            onClick = { onOpenModal(ModalFeature.InteractiveMap) },
                            modifier = Modifier.testTag("home_open_map_btn")
                        )
                        ExpressiveTonalButton(
                            text = strings.home.tileTaxiTitle,
                            icon = Icons.Default.LocalTaxi,
                            onClick = { onOpenModal(ModalFeature.TaxiDispatch) }
                        )
                        ExpressiveTonalButton(
                            text = strings.home.tileCrowdTitle,
                            icon = Icons.Default.Shield,
                            tint = tokens.dangerColor,
                            onClick = { onOpenModal(ModalFeature.CrowdGuardian) }
                        )
                        ExpressiveTonalButton(
                            text = strings.home.tileHudTitle,
                            icon = Icons.Default.DirectionsCar,
                            onClick = { onOpenModal(ModalFeature.DriverHud) }
                        )
                        ExpressiveTonalButton(
                            text = strings.home.tileVrTitle,
                            icon = Icons.Default.ViewInAr,
                            onClick = { onOpenModal(ModalFeature.VrPanorama) }
                        )
                        ExpressiveTonalButton(
                            text = strings.home.tileWikiTitle,
                            icon = Icons.Default.Headphones,
                            onClick = { onOpenModal(ModalFeature.WikipediaAudioGuide) }
                        )
                        ExpressiveTonalButton(
                            text = strings.home.tileAstroTitle,
                            icon = Icons.Default.Public,
                            onClick = { onOpenModal(ModalFeature.TelemetryAstronomy) }
                        )
                        ExpressiveTonalButton(
                            text = strings.home.tileGamesTitle,
                            icon = Icons.Default.SportsEsports,
                            onClick = { onOpenModal(ModalFeature.MiniGamesHub) }
                        )
                    }
                }
            }

            // 5. Blueprint Trip Templates
            item(key = "home_blueprints_card") {
                val blueprints = remember(strings.language) {
                    CatalogTranslationsB.localizedTripBlueprints(strings.language)
                }
                LiquidGlassCard(cornerRadius = 28.dp, modifier = Modifier.animateItem()) {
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
                                onClick = { viewModel.createPlanFromBlueprint(bp) }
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
                LiquidGlassCard(cornerRadius = 28.dp, modifier = Modifier.animateItem()) {
                    ExpressiveSectionHeader(
                        title = strings.extra.homeOsmAndFxTitle,
                        subtitle = "OpenStreetMap Overpass / Frankfurter API",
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
                            onClick = { viewModel.searchNearbyPois("all") }
                        )
                        ExpressiveTonalButton(
                            text = strings.home.weatherRefreshBtn,
                            icon = Icons.Default.Refresh,
                            onClick = { viewModel.refreshCurrencyRates() }
                        )
                    }

                    currencyRates?.let { rates ->
                        Spacer(Modifier.height(10.dp))
                        val jpy = jpyInput.toDoubleOrNull() ?: 10000.0
                        OutlinedTextField(
                            value = jpyInput,
                            onValueChange = { jpyInput = it.filter { ch -> ch.isDigit() }.take(12) },
                            label = { Text(strings.food.jpyAmountHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExpressiveBadgeChip("USD $${"%.2f".format(jpy * rates.usdRate)}", glyph = "currency")
                            ExpressiveBadgeChip("EUR €${"%.2f".format(jpy * rates.eurRate)}", glyph = "currency")
                            ExpressiveBadgeChip("KRW ₩${"%.0f".format(jpy * rates.krwRate)}", glyph = "currency")
                            ExpressiveBadgeChip("TWD NT$${"%.0f".format(jpy * rates.twdRate)}", glyph = "currency")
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
                                    Text(poi.addressOrNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                ExpressiveBadgeChip(
                                    text = "+ ${strings.extra.homeAddPoiBtn}",
                                    onClick = {
                                        viewModel.addWishPlace(poi.name, "観光", activePlan?.destinations ?: "", 3, poi.addressOrNote)
                                        viewModel.showToast(strings.services.toastSpotSavedFmt.format(poi.name))
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 7. Wish Places
            item(key = "home_wish_header") {
                LiquidGlassCard(cornerRadius = 28.dp, modifier = Modifier.animateItem()) {
                    ExpressiveSectionHeader(
                        title = strings.home.wishTitle,
                        subtitle = strings.home.wishSubtitle,
                        emoji = "pin"
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newWishName,
                            onValueChange = { newWishName = it },
                            label = { Text(strings.extra.homeAddSpotTitleHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveGradientButton(
                            text = strings.extra.homeAddPoiBtn,
                            onClick = {
                                if (newWishName.isNotBlank()) {
                                    viewModel.addWishPlace(newWishName, newWishCat, activePlan?.destinations ?: "", 3, "")
                                    newWishName = ""
                                } else {
                                    viewModel.showToast(strings.home.wishNameHint)
                                }
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val wishCategories = listOf("観光", "グルメ", "温泉", "体験")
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
                                            onToggle = { viewModel.toggleWishVisited(wish) },
                                            onDelete = { viewModel.deleteWishPlace(wish) }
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
                                    onToggle = { viewModel.toggleWishVisited(wish) },
                                    onDelete = { viewModel.deleteWishPlace(wish) }
                                )
                            }
                        }
                    }
                }
            }

            // 8. Keep Android Open Advocacy Banner
            item(key = "home_keep_android_open_banner") {
                KeepAndroidOpenBanner(
                    onShowToast = { viewModel.showToast(it) },
                    modifier = Modifier.animateItem()
                )
            }
        }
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
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = strings.home.deleteDesc, tint = dangerColor)
            }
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
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .padding(12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            CustomGlyphIcon(glyph = glyph, size = 26.dp, contentDescription = detail)
            Spacer(Modifier.width(8.dp))
            Text(temp, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(2.dp))
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}
