package com.example.core.uikit

import kotlin.math.tanh
import kotlin.math.abs
import com.example.core.platform.platformPlayHaptic
import androidx.compose.ui.util.lerp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/**
 * Bottom navigation in the current style. All seven destinations are always there, at the user's request; only
 * while the content is scrolled does Liquid Glass draw together into a [small] drop, which a touch opens again.
 */
@Composable
fun AppBottomNavigation(currentTab: MainTab, onSelectTab: (MainTab) -> Unit, modifier: Modifier = Modifier, small: Boolean = false, onGrow: () -> Unit = {}) {
    val floating = modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp).widthIn(max = 640.dp)
    if (isGlassActive()) GlassTabBar(currentTab, onSelectTab, small && isPureGlass(), onGrow, floating) else ExpressiveBottomDock(currentTab, onSelectTab, floating)
}

private fun tabIcon(tab: MainTab, selected: Boolean): ImageVector = if (selected) tab.icon else tab.outlinedIcon

/** As far as the drop swells over the bar and looks past its own rim. */
private val AROUND = 22.dp

/**
 * A glass capsule with a lens over the chosen tab. The lens can be dragged along the bar, and bends the
 * icons under it. Adapted from LiquidBottomTabs in the AndroidLiquidGlass catalog, Copyright Kyant, Apache License 2.0.
 */
@Composable
private fun GlassTabBar(currentTab: MainTab, onSelect: (MainTab) -> Unit, small: Boolean, onGrow: () -> Unit, modifier: Modifier) {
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

        // Where the drop lands on a tab, the water of the bar takes the push.
        val wave = remember { GlassWave() }
        val landed = remember { intArrayOf(currentTab.ordinal) }
        val light = LocalFloatingLight.current
        val shrink = remember { Animatable(0f, 0.001f) }
        LaunchedEffect(small) { shrink.animateTo(if (small) 1f else 0f, spring(0.68f, if (small) 210f else 260f, 0.001f)) }
        val wide = constraints.maxWidth.toFloat()
        val high = with(LocalDensity.current) { 64.dp.toPx() }
        val margin = with(LocalDensity.current) { 4.dp.toPx() }
        // Where the middle of a tab lies, and what the bar draws together around.
        val middle = remember(tabWidth, ltr, margin) { { index: Float -> margin + (if (ltr) index + 0.5f else tabs.lastIndex - index + 0.5f) * tabWidth } }
        if (pure) LaunchedEffect(drag, currentTab) {
            if (landed[0] == currentTab.ordinal) return@LaunchedEffect
            landed[0] = currentTab.ordinal
            withFrameNanos { }
            snapshotFlow { abs(drag.value - currentTab.ordinal) }.first { it < 0.08f }
            wave.start(Offset(middle(currentTab.ordinal.toFloat()), high / 2f))
        }
        val center = { middle(drag.value).coerceIn(high / 2f, wide - high / 2f) }
        val shape = {
            val s = shrink.value
            // Its near end runs ahead of the far one.
            Rect(lerp(0f, center() - high / 2f, s), 0f, lerp(wide, center() + high / 2f, s).coerceAtLeast(high * 0.5f), high)
        }
        val gathered = { index: Int ->
            Modifier.graphicsLayer {
                val s = shrink.value
                translationX = (center() - middle(index.toFloat())) * s
                alpha = if (index == currentTab.ordinal) 1f else (1f - s * 1.8f).coerceIn(0f, 1f)
            }
        }
        if (pure) Box(Modifier.matchParentSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
            val room = 30.dp
            Box(
                Modifier.gliding { Rect(0f, 0f, wide, high).inflate(room.toPx()) }.drawBackdrop(
                    backdrop = behind,
                    shape = { RectangleShape },
                    effects = {
                        vibrancy()
                        blur(5.dp.toPx())
                        wave.bend(this, Offset.Zero, 0f, Offset(room.toPx(), room.toPx()))
                        val p = drag.press * (1f - shrink.value).coerceIn(0f, 1f)
                        // A drop is higher than the pane that it was, and swings when it has formed.
                        val hurry = shrink.velocity / 9f
                        val now = shape()
                        val glass = Rect(now.left - 8.dp.toPx() * p, now.top - abs(hurry) * 2.dp.toPx(), now.right + 8.dp.toPx() * p, now.bottom + abs(hurry) * 2.dp.toPx())
                            .translate(padding + room.toPx(), padding + room.toPx())
                        goo(
                            a = glass, ra = glass.minDimension / 2f, b = Rect.Zero, rb = 0f, neck = 0f,
                            reach = 24.dp.toPx(), amount = 48.dp.toPx(), light = light(),
                            shine = if (dark) 0.60f else 0.95f, line = 1.6.dp.toPx(),
                            shade = if (dark) 0.34f else 0.16f, shadeReach = 24.dp.toPx(),
                            ruffle = 2.5.dp.toPx() * tanh(hurry), phase = shrink.value * 5f, tint = tint
                        )
                    },
                    highlight = null,
                    shadow = null
                )
            )
        }

        Row(
            (if (pure) Modifier.rocking(wave) else Modifier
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
                ))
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
                    modifier = (if (pure) gathered(tab.ordinal) else Modifier)
                        .clip(CircleShape)
                        .selectable(selected, interactionSource = null, indication = null, role = Role.Tab) { select(tab) }
                        .platformClickableCursor()
                        .readies(tab).testTag("nav_tab_${tab.route}")
                )
            }
        }

        // The same tabs in the accent color, never seen directly: only the lens shows them.
        Row(
            // Under the drop the glass goes on past the rim of the bar: an end of it in there would be seen as a second drop.
            if (pure) Modifier
                .clearAndSetSemantics { }
                .alpha(0f)
                .height(56.dp)
                .fillMaxWidth()
                .outset(AROUND)
                .layerBackdrop(tinted)
                .drawBackdrop(
                    backdrop = behind,
                    shape = { RectangleShape },
                    effects = {
                        vibrancy()
                        blur(5.dp.toPx())
                    },
                    highlight = null,
                    shadow = null,
                    onDrawSurface = { drawRect(tint) }
                )
                .padding(vertical = AROUND)
                .padding(horizontal = AROUND + 4.dp)
            else Modifier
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
            tabs.forEach { GlassTab(it, true, scheme.primary, drag, if (pure) gathered(it.ordinal) else Modifier) }
        }

        if (pure) {
            val tabPlace = { at: Float ->
                val left = if (ltr) at * tabWidth else (tabs.lastIndex - at) * tabWidth
                Rect(left, 0f, left + tabWidth, lensHeight)
            }
            // In the drop the lens is as round as that, and has no edge of its own.
            val lensPlace = { at: Float ->
                val drop = Rect(Offset(center() - margin, lensHeight / 2f), lensHeight / 2f)
                val s = shrink.value.coerceIn(0f, 1f)
                tabPlace(at).let { Rect(lerp(it.left, drop.left, s), it.top, lerp(it.right, drop.right, s), it.bottom) }
            }
            Box(Modifier.align(AbsoluteAlignment.CenterLeft).padding(horizontal = 4.dp).height(56.dp).fillMaxWidth(), contentAlignment = AbsoluteAlignment.TopLeft) {
                Box(Modifier.gliding { tabPlace(drag.value) }.then(drag.gesture))
                LiquidLens(
                    drag = drag,
                    behind = rememberCombinedBackdrop(behind, tinted),
                    window = { Rect(0f, 0f, tabs.size * tabWidth, lensHeight) },
                    place = lensPlace,
                    strength = { (1f - shrink.value).coerceIn(0f, 1f) },
                    swell = DpOffset(20.dp, 22.dp),
                    rest = (if (dark) Color.White else Color.Black).copy(alpha = 0.1f),
                    restsClear = false
                )
            }
            if (small) Box(Modifier.matchParentSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
                val label = currentTab.localizedLabel(LocalAppStrings.current)
                Box(
                    Modifier.gliding { shape() }.clip(CircleShape)
                        .clickable(interactionSource = null, indication = null, onClickLabel = LocalAppStrings.current.menuExpandDesc, role = Role.Button) {
                            platformPlayHaptic("DROP")
                            onGrow()
                        }
                        .semantics { contentDescription = label }
                        .testTag("nav_grow")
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
                        modifier = Modifier.readies(tab).testTag("rail_tab_${tab.route}").platformClickableCursor()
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
