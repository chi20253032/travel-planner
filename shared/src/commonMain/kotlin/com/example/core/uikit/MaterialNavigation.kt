package com.example.core.uikit

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalFlowGradientConfig
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.LocalUiStyle
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.fmt
import com.example.core.platform.platformClickableCursor
import com.example.ui.navigation.MainTab

/** Material allows three to five destinations in a bottom bar; the other three live behind "More". */
val PRIMARY_TABS: List<MainTab> = listOf(MainTab.HOME, MainTab.ITINERARY, MainTab.FOOD_GOODS, MainTab.WALLET_LOG)
val MORE_TABS: List<MainTab> = MainTab.entries - PRIMARY_TABS.toSet()

/** Bottom navigation in the current style. */
@Composable
fun AppBottomNavigation(currentTab: MainTab, onSelectTab: (MainTab) -> Unit, modifier: Modifier = Modifier) {
    val style = LocalUiStyle.current
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    val select: (MainTab?) -> Unit = { if (it == null) moreOpen = true else onSelectTab(it) }
    val floating = modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp)
    Box {
        when {
            style.m3e && !style.original && !style.liquid -> MaterialBar(currentTab, select, modifier)
            style.m3e -> {
                val tokens = LocalLiquidGlassTokens.current
                val edge = if (style.original && LocalFlowGradientConfig.current.enabled) {
                    Modifier.safeGradientRoundedBorder(
                        brush = rememberFlowingGradient(
                            colors = tokens.accentGradient.map { it.copy(alpha = if (tokens.isDark) 0.72f else 0.56f) },
                            spanPx = 680f,
                            verticalRatio = 0.2f
                        ),
                        cornerRadius = 32.dp,
                        strokeWidth = 1.2.dp
                    )
                } else Modifier
                StyledSurface(
                    modifier = floating.widthIn(max = 640.dp).fillMaxWidth().then(edge),
                    shape = RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shadowElevation = 6.dp,
                    nestsGlass = true,
                    floating = true
                ) {
                    // The surface forces its width on its child; each item would then take all of it.
                    Box { MaterialBar(currentTab, select, Modifier, floating = true) }
                }
            }
            style.original -> LiquidGlassBottomDock(currentTab, onSelectTab, floating)
            else -> GlassTabBar(currentTab, select, floating.widthIn(max = 640.dp))
        }
    }
    if (moreOpen) {
        MoreDestinationsSheet(
            currentTab = currentTab,
            onSelect = {
                moreOpen = false
                onSelectTab(it)
            },
            onDismiss = { moreOpen = false }
        )
    }
}

@Composable
private fun tabLabel(tab: MainTab?): String {
    val strings = LocalAppStrings.current
    return tab?.localizedShortLabel(strings) ?: strings.tabMoreShort
}

private fun tabIcon(tab: MainTab?, selected: Boolean): ImageVector =
    if (tab == null) Icons.Default.MoreHoriz else if (selected) tab.icon else tab.outlinedIcon

private fun isCurrent(tab: MainTab?, current: MainTab): Boolean = if (tab == null) current in MORE_TABS else tab == current

private fun tabTag(tab: MainTab?): String = "nav_tab_${tab?.route ?: "more"}"

private val BAR_ITEMS: List<MainTab?> = PRIMARY_TABS + null

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MaterialBar(currentTab: MainTab, onSelect: (MainTab?) -> Unit, modifier: Modifier, floating: Boolean = false) {
    val container = if (floating) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer
    val body: @Composable () -> Unit = {
        BAR_ITEMS.forEach { tab ->
            ShortNavigationBarItem(
                selected = isCurrent(tab, currentTab),
                onClick = { onSelect(tab) },
                icon = { Icon(tabIcon(tab, isCurrent(tab, currentTab)), contentDescription = null) },
                label = { Text(tabLabel(tab), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag(tabTag(tab)).platformClickableCursor()
            )
        }
    }
    if (floating) {
        ShortNavigationBar(modifier = modifier, containerColor = container, windowInsets = WindowInsets(0), content = body)
    } else {
        ShortNavigationBar(modifier = modifier, containerColor = container, content = body)
    }
}

/** A glass capsule with a lens that slides over the chosen tab. */
@Composable
private fun GlassTabBar(currentTab: MainTab, onSelect: (MainTab?) -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    StyledSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(34.dp),
        color = scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
        nestsGlass = true,
        floating = true
    ) {
        BoxWithConstraints(Modifier.padding(4.dp).height(60.dp)) {
            val itemWidth = maxWidth / BAR_ITEMS.size
            val index = BAR_ITEMS.indexOfFirst { isCurrent(it, currentTab) }.coerceAtLeast(0)
            val x by animateDpAsState(itemWidth * index, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "glass_tab")
            StyledSurface(
                modifier = Modifier.offset(x = x).width(itemWidth).height(60.dp),
                shape = RoundedCornerShape(30.dp),
                color = scheme.primaryContainer
            ) {}
            Row(Modifier.fillMaxWidth()) {
                BAR_ITEMS.forEachIndexed { i, tab ->
                    val source = remember { MutableInteractionSource() }
                    val selected = i == index
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .selectable(
                                selected = selected,
                                interactionSource = source,
                                indication = ripple(bounded = false),
                                role = Role.Tab,
                                onClick = { onSelect(tab) }
                            )
                            .platformClickableCursor()
                            .testTag(tabTag(tab)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CompositionLocalProvider(
                            LocalContentColor provides if (selected) scheme.onPrimaryContainer else scheme.onSurface
                        ) {
                            Icon(tabIcon(tab, selected), contentDescription = null, modifier = Modifier.size(24.dp))
                            Text(tabLabel(tab), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreDestinationsSheet(currentTab: MainTab, onSelect: (MainTab) -> Unit, onDismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    val scheme = MaterialTheme.colorScheme
    ExpressiveDialogShell(title = strings.tabMoreShort, emoji = "globe", onDismiss = onDismiss, modifier = Modifier.widthIn(max = 480.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MORE_TABS.forEach { tab ->
                val selected = tab == currentTab
                StyledSurface(
                    onClick = { onSelect(tab) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .platformClickableCursor()
                        .testTag(tabTag(tab)),
                    shape = MaterialTheme.shapes.large,
                    color = if (selected) scheme.secondaryContainer else scheme.surfaceContainerLow,
                    contentColor = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                    selected = selected
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(tabIcon(tab, selected), contentDescription = null)
                        Text(tab.localizedLabel(strings), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

/** The official M3E rail. It has room for all seven destinations. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MaterialRail(
    currentTab: MainTab,
    readinessScore: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenCommandPalette: () -> Unit,
    onSelectTab: (MainTab) -> Unit
) {
    val strings = LocalAppStrings.current
    val style = LocalUiStyle.current
    val tokens = LocalLiquidGlassTokens.current
    val state = rememberWideNavigationRailState(if (expanded) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed)
    LaunchedEffect(expanded) { if (expanded) state.expand() else state.collapse() }
    val plain = !style.original && !style.liquid
    val rail: @Composable () -> Unit = {
        WideNavigationRail(
            state = state,
            colors = WideNavigationRailDefaults.colors(
                containerColor = if (plain) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent
            ),
            header = {
                Column(
                    modifier = Modifier.padding(start = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ExpressiveGlassIconButton(onClick = onToggle, modifier = Modifier.testTag("rail_expand_toggle_button")) {
                        Icon(
                            imageVector = if (expanded) Icons.AutoMirrored.Filled.MenuOpen else Icons.Default.Menu,
                            contentDescription = if (expanded) strings.menuCollapseDesc else strings.menuExpandDesc
                        )
                    }
                    ExpressiveGlassIconButton(
                        onClick = onOpenCommandPalette,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.testTag("rail_command_palette_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = strings.searchBadge)
                    }
                    ExpressiveBadgeChip(
                        text = if (expanded) strings.readinessLabelTemplate.fmt(readinessScore) else "$readinessScore%",
                        color = if (readinessScore >= 75) tokens.successColor else MaterialTheme.colorScheme.primary,
                        selected = readinessScore >= 75
                    )
                }
            }
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MainTab.entries.forEach { tab ->
                    WideNavigationRailItem(
                        selected = tab == currentTab,
                        onClick = { onSelectTab(tab) },
                        icon = { Icon(tabIcon(tab, tab == currentTab), contentDescription = null) },
                        label = { Text(tab.localizedShortLabel(strings), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        railExpanded = expanded,
                        modifier = Modifier.testTag("rail_tab_${tab.route}").platformClickableCursor()
                    )
                }
            }
        }
    }
    if (plain) rail() else StyledSurface(
        modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 10.dp, end = 6.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        nestsGlass = true,
        content = rail
    )
}
