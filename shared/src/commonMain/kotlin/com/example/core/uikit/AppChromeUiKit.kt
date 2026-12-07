package com.example.core.uikit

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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.PureGlassMotion
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.fmt
import com.example.data.models.TravelPlan
import com.example.ui.navigation.MainTab

fun MainTab.localizedLabel(strings: AppStrings): String = when (this) {
    MainTab.HOME -> strings.tabHome
    MainTab.ITINERARY -> strings.tabItinerary
    MainTab.CARE -> strings.tabCare
    MainTab.FOOD_GOODS -> strings.tabFoodGoods
    MainTab.WALLET_LOG -> strings.tabWalletLog
    MainTab.COLLAB_TOOLS -> strings.tabCollabTools
    MainTab.AI_CONCIERGE -> strings.tabAiConcierge
}

fun MainTab.localizedShortLabel(strings: AppStrings): String = when (this) {
    MainTab.HOME -> strings.tabHomeShort
    MainTab.ITINERARY -> strings.tabItineraryShort
    MainTab.CARE -> strings.tabCareShort
    MainTab.FOOD_GOODS -> strings.tabFoodGoodsShort
    MainTab.WALLET_LOG -> strings.tabWalletLogShort
    MainTab.COLLAB_TOOLS -> strings.tabCollabToolsShort
    MainTab.AI_CONCIERGE -> strings.tabAiConciergeShort
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DynamicLiquidTopIsland(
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
    val strings = LocalAppStrings.current
    val islandCorner by animateDpAsState(
        targetValue = if (expanded) 28.dp else 32.dp,
        animationSpec = PureGlassMotion.defaultSpatial(),
        label = "uikit_island_corner"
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

    val dotPulse = rememberInfiniteTransition(label = "uikit_island_dot_pulse")
    val dotScale by dotPulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "uikit_island_dot_scale"
    )
    val borderWidth = if (expanded || famCode.isNotBlank()) 1.6.dp else 1.25.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .shadow(
                elevation = if (expanded) 11.dp else 7.dp,
                shape = shape,
                ambientColor = tokens.accentGradient.first().copy(alpha = 0.28f),
                spotColor = tokens.accentGradient.last().copy(alpha = 0.22f)
            )
            .clip(shape)
            .background(tokens.glassContainerStrong, shape)
            .border(width = borderWidth, brush = flowingBorder, shape = shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (tokens.isDark) 0.18f else 0.72f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.10f, 1.5f),
                        end = Offset(size.width * 0.90f, 1.5f),
                        strokeWidth = 2.2f
                    )
                }
        ) {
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
                        contentDescription = if (expanded) strings.collapseIslandDesc else strings.expandIslandDesc,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedVisibility(visible = canUndo || canRedo) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveGlassIconButton(
                                onClick = onUndo,
                                enabled = canUndo,
                                modifier = Modifier.size(48.dp).testTag("top_undo_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = strings.undoDesc)
                            }
                            ExpressiveGlassIconButton(
                                onClick = onRedo,
                                enabled = canRedo,
                                modifier = Modifier.size(48.dp).testTag("top_redo_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = strings.redoDesc)
                            }
                        }
                    }
                    ExpressiveGlassIconButton(
                        onClick = onOpenCommandPalette,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp).testTag("top_command_palette_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = strings.searchBadge, tint = MaterialTheme.colorScheme.primary)
                    }
                    ExpressiveGlassIconButton(
                        onClick = { onOpenShioriStudio(false) },
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(48.dp).testTag("top_shiori_studio_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = strings.printShioriPdf, tint = MaterialTheme.colorScheme.secondary)
                    }
                    ExpressiveGlassIconButton(
                        onClick = onOpenMap,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp).testTag("top_map_button")
                    ) {
                        Icon(Icons.Default.Map, contentDescription = strings.toolsGames.mapTitle, tint = MaterialTheme.colorScheme.primary)
                    }
                    ExpressiveGlassIconButton(
                        onClick = onOpenGuardian,
                        tint = tokens.dangerColor,
                        modifier = Modifier.size(48.dp).testTag("top_guardian_button")
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = strings.toolsGames.crowdSosTitle, tint = tokens.dangerColor)
                    }
                    ExpressiveGlassIconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(48.dp).testTag("top_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = strings.openSettings)
                    }
                    ExpressiveGlassIconButton(
                        onClick = onOpenCatalog,
                        modifier = Modifier.size(48.dp).testTag("top_catalog_button")
                    ) {
                        Icon(Icons.Default.Apps, contentDescription = strings.modals.catalogTitle)
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    expandFrom = Alignment.Top,
                    animationSpec = PureGlassMotion.defaultSpatial()
                ) + fadeIn(animationSpec = PureGlassMotion.defaultEffects()),
                exit = shrinkVertically(
                    shrinkTowards = Alignment.Top,
                    animationSpec = PureGlassMotion.defaultSpatial()
                ) + fadeOut(animationSpec = PureGlassMotion.defaultEffects())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExpressiveGlassDivider()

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
                                    text = "FAM: $famCode (${strings.copy})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { onCopyFamCode(famCode) }
                                )
                            }
                        }
                        if (conflictCount > 0) {
                            ExpressiveBadgeChip(
                                text = "${strings.modals.conflictResolveBtn} ($conflictCount)",
                                color = tokens.warningColor,
                                glyph = "warn_amber",
                                selected = true,
                                onClick = onOpenConflictDialog
                            )
                        } else if (famCode.isNotBlank()) {
                            ExpressiveBadgeChip(
                                text = strings.syncNow,
                                color = tokens.successColor,
                                glyph = "sync",
                                selected = true,
                                onClick = onSyncNow
                            )
                        } else {
                            ExpressiveBadgeChip(
                                text = strings.setupFamSync,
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
                                    text = strings.hydrationLabelTemplate.fmt(hydrationMl, hydrationTargetMl),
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
                            text = if (serverRunning) strings.webServerStop else strings.webServerStart,
                            glyph = "globe",
                            color = if (serverRunning) tokens.warningColor else MaterialTheme.colorScheme.primary,
                            selected = serverRunning,
                            onClick = onToggleServer
                        )
                        if (serverRunning && serverUrl.isNotBlank()) {
                            ExpressiveBadgeChip(
                                text = strings.openExternalBrowser,
                                glyph = "globe",
                                color = tokens.successColor,
                                onClick = onOpenServerBrowser
                            )
                        }
                        ExpressiveBadgeChip(
                            text = strings.printShioriPdf,
                            glyph = "printer",
                            color = MaterialTheme.colorScheme.primary,
                            selected = true,
                            onClick = { onOpenShioriStudio(false) }
                        )
                        ExpressiveBadgeChip(
                            text = strings.aiCodedShiori,
                            glyph = "code_spark",
                            color = MaterialTheme.colorScheme.secondary,
                            onClick = { onOpenShioriStudio(true) }
                        )
                        ExpressiveBadgeChip(
                            text = if (isDark) strings.switchToLight else strings.switchToDark,
                            glyph = if (isDark) "weather_sun" else "moon_crescent",
                            onClick = onToggleDark
                        )
                        val readinessText = strings.readinessLabelTemplate.fmt(readinessScore) +
                            if (alertCount > 0) " (!${alertCount})" else ""
                        ExpressiveBadgeChip(
                            text = readinessText,
                            glyph = "check_shield",
                            color = if (readinessScore >= 75) tokens.successColor else MaterialTheme.colorScheme.primary,
                            selected = true,
                            onClick = onOpenCommandPalette
                        )
                        ExpressiveBadgeChip(
                            text = strings.openSettings,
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

@Composable
fun LiquidGlassBottomDock(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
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

    val spatialIntSizeSpec = PureGlassMotion.fastSpatial<IntSize>()
    val effectsFloatSpec = PureGlassMotion.fastEffects<Float>()
    val dockBorderBrush = rememberFlowingGradientBrush(tokens.accentGradient + tokens.glassBorderStart, spanPx = 680f, verticalRatio = 0.1f)
    val activePillBrush = rememberFlowingGradientBrush(tokens.accentGradient, spanPx = 280f, verticalRatio = 0.2f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(18.dp, shape, ambientColor = tokens.accentGradient.first().copy(alpha = 0.30f))
            .clip(shape)
            .background(tokens.glassContainerStrong, shape)
            .border(width = 1.6.dp, brush = dockBorderBrush, shape = shape)
    ) {
        Row(
            modifier = Modifier
                .drawBehind {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (tokens.isDark) 0.18f else 0.65f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.08f, 1.5f),
                        end = Offset(size.width * 0.92f, 1.5f),
                        strokeWidth = 2f
                    )
                }
                .onSizeChanged { viewportWidthPx = it.width }
                .horizontalScroll(scroll)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val tabLabel = tab.localizedLabel(strings)
                val tabShort = tab.localizedShortLabel(strings)
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (isPressed) 0.94f else 1f,
                    animationSpec = PureGlassMotion.fastSpatial(),
                    label = "uikit_dock_scale_${tab.route}"
                )
                val cornerRadius by animateDpAsState(
                    targetValue = when {
                        isPressed -> 12.dp
                        selected -> 26.dp
                        else -> 18.dp
                    },
                    animationSpec = PureGlassMotion.fastSpatial(),
                    label = "uikit_dock_corner_${tab.route}"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = PureGlassMotion.fastEffects(),
                    label = "uikit_dock_tint_${tab.route}"
                )
                val activeAlpha by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = effectsFloatSpec,
                    label = "uikit_dock_bg_${tab.route}"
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
                            contentDescription = tabLabel,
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
                                    text = tabShort,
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

@Composable
fun ExpressiveNavigationRail(
    currentTab: MainTab,
    readinessScore: Int,
    onOpenCommandPalette: () -> Unit,
    onSelectTab: (MainTab) -> Unit
) {
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    var isExpanded by remember { mutableStateOf(false) }
    val railWidth by animateDpAsState(
        targetValue = if (isExpanded) 216.dp else 82.dp,
        animationSpec = PureGlassMotion.defaultSpatial(),
        label = "uikit_custom_rail_width"
    )
    val railBorderBrush = rememberFlowingGradientBrush(
        colors = listOf(tokens.glassBorderStart, tokens.accentGradient.first().copy(alpha = 0.45f), tokens.glassBorderEnd),
        spanPx = 420f,
        verticalRatio = 0.65f
    )
    val activePillBrush = rememberFlowingGradientBrush(tokens.accentGradient, spanPx = 280f, verticalRatio = 0.2f)
    val railShape = RoundedCornerShape(30.dp)

    Box(
        modifier = Modifier
            .width(railWidth)
            .fillMaxHeight()
            .padding(start = 10.dp, top = 8.dp, bottom = 10.dp, end = 6.dp)
            .shadow(10.dp, railShape, ambientColor = tokens.accentGradient.first().copy(alpha = 0.24f))
            .clip(railShape)
            .background(tokens.glassContainerStrong, railShape)
            .border(1.3.dp, railBorderBrush, railShape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = if (isExpanded) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (isExpanded) Arrangement.SpaceBetween else Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExpressiveGlassIconButton(
                    onClick = { isExpanded = !isExpanded },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("rail_expand_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.AutoMirrored.Filled.MenuOpen else Icons.Default.Menu,
                        contentDescription = if (isExpanded) strings.menuCollapseDesc else strings.menuExpandDesc
                    )
                }
                if (isExpanded) {
                    ExpressiveGlassIconButton(
                        onClick = onOpenCommandPalette,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("rail_command_palette_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = strings.searchBadge,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            if (!isExpanded) {
                ExpressiveGlassIconButton(
                    onClick = onOpenCommandPalette,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("rail_command_palette_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = strings.searchBadge,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            ExpressiveBadgeChip(
                text = if (isExpanded) strings.readinessLabelTemplate.fmt(readinessScore) else "${readinessScore}%",
                color = if (readinessScore >= 75) tokens.successColor else MaterialTheme.colorScheme.primary,
                selected = readinessScore >= 75,
                modifier = if (isExpanded) Modifier.fillMaxWidth() else Modifier
            )

            ExpressiveGlassDivider()

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    val itemShape = RoundedCornerShape(18.dp)
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = PureGlassMotion.fastEffects(),
                        label = "uikit_rail_tint_${tab.route}"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(itemShape)
                            .then(
                                if (selected) {
                                    Modifier
                                        .background(activePillBrush)
                                        .border(1.dp, Color.White.copy(alpha = 0.42f), itemShape)
                                } else {
                                    Modifier.background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                                }
                            )
                            .clickable { onSelectTab(tab) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("rail_tab_${tab.route}"),
                        contentAlignment = if (isExpanded) Alignment.CenterStart else Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.localizedLabel(strings),
                                tint = labelColor,
                                modifier = Modifier.size(21.dp)
                            )
                            if (isExpanded) {
                                Text(
                                    text = tab.localizedShortLabel(strings),
                                    color = labelColor,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
