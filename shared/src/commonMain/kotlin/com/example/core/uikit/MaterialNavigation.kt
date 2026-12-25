package com.example.core.uikit

import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.LocalFlowGradientConfig
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.LocalUiStyle
import com.example.core.i18n.LocalAppStrings
import com.example.core.platform.fmt
import com.example.core.platform.platformClickableCursor
import com.example.ui.navigation.MainTab
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.roundToInt

/** Bottom navigation in the current style. All seven destinations are always there, at the user's request. */
@Composable
fun AppBottomNavigation(currentTab: MainTab, onSelectTab: (MainTab) -> Unit, modifier: Modifier = Modifier) {
    val floating = modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp).widthIn(max = 640.dp)
    if (isGlassActive()) GlassTabBar(currentTab, onSelectTab, floating) else ExpressiveBottomDock(currentTab, onSelectTab, floating)
}

private fun tabIcon(tab: MainTab, selected: Boolean): ImageVector = if (selected) tab.icon else tab.outlinedIcon

/**
 * A glass capsule with a lens over the chosen tab. The lens can be dragged along the bar, and bends the
 * icons under it. Adapted from LiquidBottomTabs in the AndroidLiquidGlass catalog, Copyright Kyant, Apache License 2.0.
 */
@Composable
private fun GlassTabBar(currentTab: MainTab, onSelect: (MainTab) -> Unit, modifier: Modifier) {
    val behind = LocalGlassBackdrop.current ?: return
    val scheme = MaterialTheme.colorScheme
    val style = LocalUiStyle.current
    val tokens = LocalLiquidGlassTokens.current
    val dark = tokens.isDark
    val tabs = MainTab.entries
    val tint = glassTint(scheme.surfaceContainerLowest, scheme.onSurface, floating = true)
    val tinted = rememberLayerBackdrop()
    val scope = rememberCoroutineScope()
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val current by rememberUpdatedState(currentTab)
    val select by rememberUpdatedState(onSelect)
    val edge = if (style.original && LocalFlowGradientConfig.current.enabled) {
        Modifier.safeGradientRoundedBorder(
            brush = rememberFlowingGradient(tokens.accentGradient.map { it.copy(alpha = 0.32f) }, spanPx = 680f, verticalRatio = 0.2f),
            cornerRadius = 32.dp,
            strokeWidth = 1.dp
        )
    } else Modifier

    BoxWithConstraints(modifier.fillMaxWidth().then(edge), contentAlignment = Alignment.CenterStart) {
        val tabWidth by rememberUpdatedState((constraints.maxWidth - with(LocalDensity.current) { 8.dp.toPx() }) / tabs.size)
        val pure = isPureGlass()
        val lensHeight = with(LocalDensity.current) { 56.dp.toPx() }
        val drag = remember(scope, ltr, pure) {
            GlassDrag(
                scope = scope,
                initial = currentTab.ordinal.toFloat(),
                last = tabs.lastIndex.toFloat(),
                pressedScale = 78f / 56f,
                flows = pure,
                onMove = { amount -> dragTo(target + amount.x / tabWidth * if (ltr) 1f else -1f) },
                onStop = {
                    val chosen = tabs[target.roundToInt().coerceIn(tabs.indices)]
                    glideTo(chosen.ordinal.toFloat())
                    if (chosen != current) select(chosen)
                }
            )
        }
        LaunchedEffect(drag, currentTab) {
            if (drag.target != currentTab.ordinal.toFloat()) drag.glideTo(currentTab.ordinal.toFloat())
        }

        Row(
            Modifier
                .drawBackdrop(
                    backdrop = behind,
                    shape = { CircleShape },
                    effects = {
                        vibrancy()
                        blur(5.dp.toPx())
                        lens(24.dp.toPx(), 48.dp.toPx(), chromaticAberration = true)
                    },
                    highlight = { edgeHighlight(dark) },
                    layerBlock = {
                        val scale = 1f + 16.dp.toPx() / size.width * drag.press
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = {
                        drawRect(tint)
                    }
                )
                .height(64.dp)
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            tabs.forEach { tab ->
                val selected = tab == currentTab
                GlassTab(
                    tab = tab,
                    selected = selected,
                    color = scheme.onSurface,
                    drag = drag,
                    modifier = Modifier
                        .clip(CircleShape)
                        .selectable(selected, interactionSource = null, indication = null, role = Role.Tab) { select(tab) }
                        .platformClickableCursor()
                        .testTag("nav_tab_${tab.route}")
                )
            }
        }

        // The same tabs in the accent color, never seen directly: only the lens shows them.
        Row(
            Modifier
                .clearAndSetSemantics { }
                .alpha(0f)
                .layerBackdrop(tinted)
                .drawBackdrop(
                    backdrop = behind,
                    shape = { CircleShape },
                    effects = {
                        vibrancy()
                        blur(5.dp.toPx())
                        lens(24.dp.toPx() * drag.press, 24.dp.toPx() * drag.press)
                    },
                    highlight = { edgeHighlight(dark).let { it.copy(alpha = it.alpha * drag.press) } },
                    onDrawSurface = { drawRect(tint) }
                )
                .height(56.dp)
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
        ) {
            tabs.forEach { GlassTab(it, true, scheme.primary, drag, Modifier) }
        }

        if (pure) {
            val tabPlace = { at: Float ->
                val left = if (ltr) at * tabWidth else (tabs.lastIndex - at) * tabWidth
                Rect(left, 0f, left + tabWidth, lensHeight)
            }
            Box(Modifier.align(AbsoluteAlignment.CenterLeft).padding(horizontal = 4.dp).height(56.dp).fillMaxWidth(), contentAlignment = AbsoluteAlignment.TopLeft) {
                Box(Modifier.gliding { tabPlace(drag.value) }.then(drag.gesture))
                LiquidLens(
                    drag = drag,
                    behind = rememberCombinedBackdrop(behind, tinted),
                    window = { Rect(0f, 0f, tabs.size * tabWidth, lensHeight) },
                    place = tabPlace,
                    swell = DpOffset(20.dp, 22.dp),
                    rest = (if (dark) Color.White else Color.Black).copy(alpha = 0.1f),
                    restsClear = false
                )
            }
        } else Box(
            Modifier
                .padding(horizontal = 4.dp)
                .graphicsLayer {
                    translationX = if (ltr) drag.value * tabWidth else -drag.value * tabWidth
                }
                .then(drag.gesture)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(behind, tinted),
                    shape = { CircleShape },
                    effects = { lens(10.dp.toPx() * drag.press, 14.dp.toPx() * drag.press, chromaticAberration = true) },
                    highlight = { edgeHighlight(dark).let { it.copy(alpha = it.alpha * drag.press) } },
                    shadow = { Shadow(alpha = drag.press) },
                    innerShadow = { InnerShadow(radius = 8.dp * drag.press, alpha = drag.press) },
                    layerBlock = {
                        val pull = drag.velocity / 10f
                        scaleX = drag.scaleX / (1f - (pull * 0.75f).coerceIn(-0.2f, 0.2f))
                        scaleY = drag.scaleY * (1f - (pull * 0.25f).coerceIn(-0.2f, 0.2f))
                    },
                    onDrawSurface = {
                        drawRect((if (dark) Color.White else Color.Black).copy(alpha = 0.1f * (1f - drag.press)))
                        drawRect(Color.Black.copy(alpha = 0.03f * drag.press))
                    }
                )
                .height(56.dp)
                .fillMaxWidth(1f / tabs.size)
        )
    }
}

@Composable
private fun RowScope.GlassTab(tab: MainTab, selected: Boolean, color: Color, drag: GlassDrag, modifier: Modifier) {
    val strings = LocalAppStrings.current
    Column(
        modifier = modifier
            .weight(1f)
            .fillMaxHeight()
            .graphicsLayer {
                val scale = 1f + 0.2f * drag.press
                scaleX = scale
                scaleY = scale
            },
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(tabIcon(tab, selected), contentDescription = tab.localizedLabel(strings), tint = color, modifier = Modifier.size(24.dp))
        BasicText(
            text = tab.localizedShortLabel(strings),
            style = MaterialTheme.typography.labelSmall.copy(color = color, letterSpacing = 0.sp),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 11.sp, stepSize = 0.5.sp)
        )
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
