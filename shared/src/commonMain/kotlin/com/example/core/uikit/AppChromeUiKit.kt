package com.example.core.uikit

import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.mutableStateMapOf
import com.example.core.designsystem.LocalUiStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.CustomGlyphIcon
import com.example.core.designsystem.LocalFlowGradientConfig
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.V70Translations
import com.example.core.platform.fmt
import com.example.core.platform.platformClickableCursor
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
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
    hydrationMl: () -> Int,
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
    unreadFamilyAlertCount: Int = 0,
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
    onToggleDark: () -> Unit,
    scrolled: Boolean = false
) {
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    val islandCorner by animateDpAsState(
        targetValue = if (expanded) 26.dp else 30.dp,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "m3e_island_corner"
    )
    val style = LocalUiStyle.current
    // Material alone uses a flat top app bar across the full width instead of the floating island.
    val flatBar = !style.original && !style.liquid
    val shape = if (flatBar) RectangleShape else RoundedCornerShape(islandCorner.coerceAtLeast(16.dp))

    val dotScale = heartbeat(0.88f, 1.24f, 1200)

    val flowConfig = LocalFlowGradientConfig.current
    val useFlowingBorder = flowConfig.enabled && (expanded || famCode.isNotBlank() || serverRunning)
    val islandBorderBrush = if (useFlowingBorder) {
        rememberFlowingGradient(
            colors = tokens.accentGradient.map { it.copy(alpha = if (style.liquid) 0.30f else 0.65f) },
            spanPx = 720f,
            verticalRatio = 0.22f
        )
    } else null
    val safeCorner = islandCorner.coerceAtLeast(16.dp)

    StyledSurface(
        nestsGlass = true,
        floating = style.pureLiquid,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (flatBar) Modifier else Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
            .then(
                if (islandBorderBrush != null) {
                    Modifier.safeGradientRoundedBorder(
                        brush = islandBorderBrush,
                        cornerRadius = safeCorner,
                        strokeWidth = 1.25.dp
                    )
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = when {
            !flatBar -> MaterialTheme.colorScheme.surfaceContainerHigh
            expanded || scrolled -> MaterialTheme.colorScheme.surfaceContainer
            else -> MaterialTheme.colorScheme.surface
        },
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = if (flatBar) 0.dp else if (expanded) 6.dp else 2.dp,
        border = if (islandBorderBrush != null || !style.original || style.liquid) null else BorderStroke(
            width = if (expanded || famCode.isNotBlank()) 1.2.dp else 0.8.dp,
            color = if (famCode.isNotBlank() || serverRunning) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            }
        )
    ) {
        BoxWithConstraints {
          val roomForAll = maxWidth >= 600.dp
          // On a phone "undo" and "redo" take the places of two buttons, which go in the menu meanwhile.
          // So does the name of the trip on a narrow phone or in large letters: one more goes there then.
          val cramped = maxWidth < 380.dp && LocalDensity.current.fontScale > 1.1f || LocalDensity.current.fontScale > 1.25f
          val mapInMenu = !roomForAll && (canUndo || canRedo || cramped)
          val searchInMenu = !roomForAll && (canRedo || cramped)
          val badge: @Composable () -> Unit = {
              if (daysBadge != null && !flatBar) {
                  LiquidText(
                      text = daysBadge,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Clip,
                      modifier = Modifier
                          .clip(RoundedCornerShape(10.dp))
                          .background(MaterialTheme.colorScheme.primary)
                          .padding(horizontal = 7.dp, vertical = 2.dp)
                  )
              }
          }
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (flatBar) Modifier.heightIn(min = 64.dp).padding(horizontal = 4.dp) else Modifier.padding(horizontal = 12.dp, vertical = 6.dp)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StyledSurface(
                    onClick = onToggleExpand,
                    modifier = Modifier
                        .weight(1f)
                        .platformClickableCursor()
                        .testTag("dynamic_island_toggle"),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .graphicsLayer {
                                    scaleX = dotScale.value
                                    scaleY = dotScale.value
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
                                LiquidText(
                                    text = tripTitle,
                                    style = if (flatBar) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
                                    fontWeight = if (flatBar) null else FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (roomForAll) badge()
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                // Beside the buttons of a phone the name of the trip needs the first line for itself.
                                if (!roomForAll) badge()
                                val says = listOfNotNull(daysBadge.takeIf { flatBar }, weatherBadge.ifBlank { null }).joinToString("・")
                                if (weatherBadge.isNotBlank()) CustomGlyphIcon(glyph = weatherGlyph, size = 14.dp)
                                if (says.isNotEmpty()) LiquidText(
                                    text = says,
                                    style = if (flatBar) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
                                    color = if (flatBar) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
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
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedVisibility(
                        visible = canUndo || canRedo,
                        enter = if (style.pureLiquid) scaleIn(spring(0.5f, 320f), 0.2f) + expandHorizontally(spring(0.7f, 320f), clip = false) + fadeIn(spring(1f, 500f)) else fadeIn() + expandHorizontally(),
                        exit = if (style.pureLiquid) scaleOut(spring(1f, 420f), 0.2f) + shrinkHorizontally(spring(1f, 420f), clip = false) + fadeOut(spring(1f, 700f)) else fadeOut() + shrinkHorizontally()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveGlassIconButton(
                                onClick = onUndo,
                                enabled = canUndo,
                                modifier = Modifier.size(48.dp).testTag("top_undo_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = strings.undoDesc)
                            }
                            if (roomForAll || canRedo) ExpressiveGlassIconButton(
                                onClick = onRedo,
                                enabled = canRedo,
                                modifier = Modifier.size(48.dp).testTag("top_redo_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = strings.redoDesc)
                            }
                        }
                    }
                    if (unreadFamilyAlertCount > 0) {
                        ExpressiveActionChip(
                            text = "$unreadFamilyAlertCount",
                            glyph = "bell",
                            color = tokens.warningColor,
                            selected = true,
                            onClick = onOpenFamilyCollab,
                            modifier = Modifier.testTag("top_family_alert_badge")
                        )
                    }
                    if (!searchInMenu) ExpressiveGlassIconButton(
                        onClick = onOpenCommandPalette,
                        tint = if (flatBar) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp).testTag("top_command_palette_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = strings.searchBadge)
                    }
                    if (!mapInMenu) ExpressiveGlassIconButton(
                        onClick = onOpenMap,
                        tint = if (flatBar) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp).testTag("top_map_button")
                    ) {
                        Icon(Icons.Default.Map, contentDescription = strings.toolsGames.mapTitle)
                    }
                    ExpressiveGlassIconButton(
                        onClick = onOpenGuardian,
                        tint = tokens.dangerColor,
                        modifier = Modifier.size(48.dp).testTag("top_guardian_button")
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = strings.toolsGames.crowdSosTitle)
                    }
                    if (roomForAll) {
                        ExpressiveGlassIconButton(
                            onClick = { onOpenShioriStudio(false) },
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(48.dp).testTag("top_shiori_studio_button")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = strings.printShioriPdf)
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
                    } else {
                        // Six buttons leave no room for the trip name on a phone, so the rest go in a menu.
                        var moreOpen by remember { mutableStateOf(false) }
                        Box {
                            ExpressiveGlassIconButton(
                                onClick = { moreOpen = true },
                                modifier = Modifier.size(48.dp).testTag("top_more_button")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = strings.menuExpandDesc)
                            }
                            ExpressiveGlassDropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                                if (searchInMenu) TopMenuItem(strings.searchBadge, Icons.Default.Search, "top_command_palette_button") {
                                    moreOpen = false
                                    onOpenCommandPalette()
                                }
                                if (mapInMenu) TopMenuItem(strings.toolsGames.mapTitle, Icons.Default.Map, "top_map_button") {
                                    moreOpen = false
                                    onOpenMap()
                                }
                                TopMenuItem(strings.printShioriPdf, Icons.Default.Print, "top_shiori_studio_button") {
                                    moreOpen = false
                                    onOpenShioriStudio(false)
                                }
                                TopMenuItem(strings.openSettings, Icons.Default.Settings, "top_settings_button") {
                                    moreOpen = false
                                    onOpenSettings()
                                }
                                TopMenuItem(strings.modals.catalogTitle, Icons.Default.Apps, "top_catalog_button") {
                                    moreOpen = false
                                    onOpenCatalog()
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = if (style.pureLiquid) wellIn() else expandVertically(
                    expandFrom = Alignment.Top,
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                ) + fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = if (style.pureLiquid) wellOut() else shrinkVertically(
                    shrinkTowards = Alignment.Top,
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                ) + fadeOut(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec())
            ) {
                Column(
                    modifier = focusing()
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
                                    modifier = Modifier
                                        .platformClickableCursor()
                                        .clickable { onCopyFamCode(famCode) }
                                )
                            }
                        }
                        if (conflictCount > 0) {
                            ExpressiveActionChip(
                                text = "${strings.modals.conflictResolveBtn} ($conflictCount)",
                                color = tokens.warningColor,
                                glyph = "warn_amber",
                                selected = true,
                                onClick = onOpenConflictDialog
                            )
                        } else if (famCode.isNotBlank()) {
                            ExpressiveActionChip(
                                text = strings.syncNow,
                                color = tokens.successColor,
                                glyph = "sync",
                                selected = true,
                                onClick = onSyncNow
                            )
                        } else {
                            ExpressiveActionChip(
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
                                    text = strings.hydrationLabelTemplate.fmt(hydrationMl(), hydrationTargetMl),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            ExpressiveWaveProgressBar(
                                progress = (hydrationMl().toFloat() / hydrationTargetMl.coerceAtLeast(1)).coerceIn(0f, 1f),
                                height = 10.dp
                            )
                        }
                        ExpressiveActionChip("+200ml", color = MaterialTheme.colorScheme.tertiary, glyph = "water", onClick = onHydrationBoost)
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
                            ExpressiveActionChip(
                                text = strings.openExternalBrowser,
                                glyph = "globe",
                                color = tokens.successColor,
                                onClick = onOpenServerBrowser
                            )
                        }
                        ExpressiveActionChip(
                            text = strings.printShioriPdf,
                            glyph = "printer",
                            color = MaterialTheme.colorScheme.primary,
                            selected = true,
                            onClick = { onOpenShioriStudio(false) }
                        )
                        ExpressiveActionChip(
                            text = strings.aiCodedShiori,
                            glyph = "code_spark",
                            color = MaterialTheme.colorScheme.secondary,
                            onClick = { onOpenShioriStudio(true) }
                        )
                        ExpressiveActionChip(
                            text = if (isDark) strings.switchToLight else strings.switchToDark,
                            glyph = if (isDark) "weather_sun" else "moon_crescent",
                            onClick = onToggleDark
                        )
                        val readinessText = strings.readinessLabelTemplate.fmt(readinessScore) +
                            if (alertCount > 0) " (!${alertCount})" else ""
                        ExpressiveActionChip(
                            text = readinessText,
                            glyph = "check_shield",
                            color = if (readinessScore >= 75) tokens.successColor else MaterialTheme.colorScheme.primary,
                            selected = true,
                            onClick = onOpenCommandPalette
                        )
                        if (unreadFamilyAlertCount > 0) {
                            ExpressiveActionChip(
                                text = "${V70Translations.forLanguage(strings.language).familyAlertsTitle} ($unreadFamilyAlertCount)",
                                glyph = "bell",
                                color = tokens.warningColor,
                                selected = true,
                                onClick = onOpenFamilyCollab,
                                modifier = Modifier.testTag("expanded_family_alert_chip")
                            )
                        }
                        ExpressiveActionChip(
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
}

@Composable
private fun TopMenuItem(text: String, icon: ImageVector, tag: String, onClick: () -> Unit) {
    ExpressiveGlassDropdownItem(
        text = { Text(text) },
        onClick = onClick,
        leadingIcon = { Icon(icon, contentDescription = null) },
        modifier = Modifier.testTag(tag)
    )
}

/**
 * Floating pill bar with all seven destinations side by side; the chosen one opens up to show its name.
 * The original style adds a flowing gradient rim, M3E uses its plain Material colors.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveBottomDock(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val shape = RoundedCornerShape(32.dp)
    val spatialIntSizeSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()
    val effectsFloatSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    val tokens = LocalLiquidGlassTokens.current
    val flowConfig = LocalFlowGradientConfig.current
    val original = LocalUiStyle.current.original
    val blend = LocalUiStyle.current.solidBlend
    var mark by remember { mutableStateOf(Rect.Zero) }
    val dockBorderBrush = if (original && flowConfig.enabled) {
        rememberFlowingGradient(
            colors = tokens.accentGradient.map { it.copy(alpha = if (tokens.isDark) 0.72f else 0.56f) },
            spanPx = 680f,
            verticalRatio = 0.2f
        )
    } else null

    StyledSurface(
        nestsGlass = true,
        floating = true,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (dockBorderBrush != null) {
                    Modifier.safeGradientRoundedBorder(
                        brush = dockBorderBrush,
                        cornerRadius = 32.dp,
                        strokeWidth = 1.2.dp
                    )
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = if (original) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
        border = if (dockBorderBrush != null || !original) null else BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .then(if (blend) Modifier.slidingMark(currentTab, { mark }, MaterialTheme.colorScheme.primary) else Modifier),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val tabLabel = tab.localizedLabel(strings)
                val tabShort = tab.localizedShortLabel(strings)
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val cornerRadius by animateDpAsState(
                    targetValue = when {
                        isPressed -> 12.dp
                        selected -> 26.dp
                        else -> 18.dp
                    },
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "m3e_dock_corner_${tab.route}"
                )
                val pillBg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "m3e_dock_bg_${tab.route}"
                )
                val pillFg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "m3e_dock_fg_${tab.route}"
                )

                // Seven targets share a phone's width, so they take what there is instead of 48dp each.
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 40.dp) { StyledSurface(
                    role = Role.Tab,
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier
                        .then(if (selected) Modifier else Modifier.weight(1f))
                        .heightIn(min = 48.dp)
                        .then(if (blend && selected) Modifier.onPlaced { mark = Rect(it.positionInParent(), it.size.toSize()) } else Modifier)
                        .platformClickableCursor()
                        .readies(tab).testTag("nav_tab_${tab.route}"),
                    shape = RoundedCornerShape(cornerRadius.coerceAtLeast(8.dp)),
                    color = if (blend) Color.Transparent else pillBg,
                    contentColor = pillFg,
                    interactionSource = interactionSource
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (selected) 14.dp else 0.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected || original) tab.icon else tab.outlinedIcon,
                            contentDescription = tabLabel,
                            modifier = Modifier.size(22.dp)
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
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                } }
            }
        }
    }
}

/**
 * Genuine Material 3 Expressive Expandable Navigation Rail with active tonal capsule pills & native ripples.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveNavigationRail(
    currentTab: MainTab,
    readinessScore: Int,
    onOpenCommandPalette: () -> Unit,
    onSelectTab: (MainTab) -> Unit
) {
    val tokens = LocalLiquidGlassTokens.current
    val strings = LocalAppStrings.current
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    val railWidth by animateDpAsState(
        targetValue = if (isExpanded) 224.dp else 84.dp,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "m3e_rail_width"
    )

    if (LocalUiStyle.current.m3e) {
        MaterialRail(currentTab, readinessScore, isExpanded, { isExpanded = !isExpanded }, onOpenCommandPalette, onSelectTab)
        return
    }
    StyledSurface(
        nestsGlass = true,
        floating = LocalUiStyle.current.pureLiquid,
        modifier = Modifier
            .width(railWidth)
            .fillMaxHeight()
            .padding(start = 10.dp, top = 8.dp, bottom = 10.dp, end = 6.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 2.dp,
        border = BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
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
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("rail_command_palette_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = strings.searchBadge
                        )
                    }
                }
            }
            if (!isExpanded) {
                ExpressiveGlassIconButton(
                    onClick = onOpenCommandPalette,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("rail_command_palette_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = strings.searchBadge
                    )
                }
            }

            if (isExpanded) {
                ExpressiveBadgeChip(
                    text = strings.readinessLabelTemplate.fmt(readinessScore),
                    color = if (readinessScore >= 75) tokens.successColor else MaterialTheme.colorScheme.primary,
                    selected = readinessScore >= 75,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // A chip's padding would cut the number off in the narrow rail.
                Text("$readinessScore%", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }

            ExpressiveGlassDivider()

            val pure = isPureGlass()
            val cells = remember { mutableStateMapOf<Int, Rect>() }
            // On a low window the last of them would lie below its edge.
            Box(if (pure) Modifier.weight(1f).verticalScroll(rememberScrollState()) else Modifier.weight(1f)) { if (pure) GlassGlider(cells, currentTab.ordinal, MainTab.entries.lastIndex, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
            Column(
                modifier = if (pure) Modifier.fillMaxWidth() else Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(if (pure) 2.dp else 6.dp)
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    val itemBg by animateColorAsState(
                        targetValue = if (selected && !pure) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "m3e_rail_bg_${tab.route}"
                    )
                    val itemFg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "m3e_rail_fg_${tab.route}"
                    )
                    StyledSurface(
                        role = Role.Tab,
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier
                            .onPlaced { cells[tab.ordinal] = Rect(it.positionInParent(), it.size.toSize()) }
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .platformClickableCursor()
                            .readies(tab).testTag("rail_tab_${tab.route}"),
                        shape = RoundedCornerShape(24.dp),
                        color = itemBg,
                        contentColor = itemFg
                    ) {
                        // A picture alone leaves the family guessing; the word below it does not.
                        if (pure && !isExpanded) Column(
                            modifier = Modifier.padding(horizontal = 1.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
                        ) {
                            Icon(tab.icon, contentDescription = null, modifier = Modifier.size(21.dp))
                            Text(
                                text = tab.localizedShortLabel(strings),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 0.sp),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (isExpanded) {
                                Arrangement.spacedBy(12.dp)
                            } else {
                                Arrangement.Center
                            }
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.localizedLabel(strings),
                                modifier = Modifier.size(21.dp)
                            )
                            if (isExpanded) {
                                Text(
                                    text = tab.localizedShortLabel(strings),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } }
        }
    }
}
