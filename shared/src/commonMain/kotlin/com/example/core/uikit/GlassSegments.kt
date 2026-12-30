package com.example.core.uikit

import androidx.compose.ui.unit.DpOffset
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.platform.platformClickableCursor
import com.example.core.platform.platformPlayHaptic
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** How far the lens may rise over the bar it runs in. */
private val Rise = 9.dp

/** Round at both ends, like the bar, but with room above and below for the lens to rise into. */
private object SegmentWindow : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val rise = with(density) { Rise.toPx() }
        val height = size.height + rise * 2
        return Outline.Rounded(RoundRect(0f, -rise, size.width, size.height + rise, CornerRadius(height / 2f)))
    }
}

private fun SnapshotStateMap<Int, Rect>.at(position: Float): Rect? {
    val low = floor(position).toInt().coerceIn(0, (size - 1).coerceAtLeast(0))
    val from = this[low] ?: return null
    val to = this[low + 1] ?: return from
    return lerp(from, to, (position - low).coerceIn(0f, 1f))
}

/**
 * Choices in one bar of glass. The chosen one lies under a lens that glides to the next, or is pulled there
 * with a finger: it shows the same words in the accent color and bends them at its rim.
 */
@Composable
internal fun GlassSegmentedGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    scrollable: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val floats = LocalFloats.current
    val panel = rememberLayerBackdrop()
    val dyed = rememberLayerBackdrop()
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val cells = remember(options.size) { mutableStateMapOf<Int, Rect>() }
    val current by rememberUpdatedState(selectedIndex)
    val choose by rememberUpdatedState(onSelect)
    val pure = isPureGlass()
    val drag = remember(scope, options.size, pure) {
        GlassDrag(
            scope = scope,
            initial = selectedIndex.coerceIn(0, options.lastIndex.coerceAtLeast(0)).toFloat(),
            last = options.lastIndex.coerceAtLeast(0).toFloat(),
            pressedScale = 1.2f,
            takesGesture = true,
            flows = pure,
            onMove = { amount ->
                val low = floor(target).toInt().coerceIn(0, (options.lastIndex - 1).coerceAtLeast(0))
                val from = cells[low]
                val to = cells[low + 1]
                if (from != null && to != null) dragTo(target + amount.x / (to.center.x - from.center.x))
            },
            onStop = {
                val chosen = target.roundToInt()
                glideTo(chosen.toFloat())
                if (chosen != current) {
                    platformPlayHaptic("TICK")
                    choose(chosen)
                    scope.launch {
                        // Whoever owns the choice may have refused it.
                        delay(250)
                        if (current >= 0 && target != current.toFloat()) glideTo(current.toFloat())
                    }
                }
            }
        )
    }
    LaunchedEffect(drag, selectedIndex) {
        if (selectedIndex >= 0 && drag.target != selectedIndex.toFloat()) drag.glideTo(selectedIndex.toFloat())
    }
    if (scrollable) {
        // What is chosen, and the lens while it is pulled, stay in view.
        LaunchedEffect(drag, scroll) {
            snapshotFlow { cells.at(drag.value)?.let { it to scroll.viewportSize } }.collect { state ->
                val (cell, view) = state ?: return@collect
                if (view <= 0 || (drag.press == 0f && drag.value != drag.target)) return@collect
                val left = cell.left + 0f
                val right = cell.right + scrollPadding
                if (left < scroll.value) scroll.scrollTo(left.roundToInt())
                else if (right > scroll.value + view) scroll.scrollTo((right - view).roundToInt())
            }
        }
    }

    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier.matchParentSize().liquidGlass(
                RoundedCornerShape(30.dp),
                glassTint(scheme.surfaceContainerHigh, scheme.onSurface, floating = floats),
                exportTo = panel,
                floating = floats
            )
        )
        CompositionLocalProvider(LocalGlassBackdrop provides panel, LocalInGlass provides true, LocalFloats provides false) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(SegmentWindow)
                    .then(if (scrollable) Modifier.horizontalScroll(scroll) else Modifier)
                    .padding(5.dp),
                contentAlignment = AbsoluteAlignment.TopLeft
            ) {
                Row(
                    if (scrollable) Modifier else Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    options.forEachIndexed { index, label ->
                        CompositionLocalProvider(LocalQuietPress provides true) { StyledSurface(
                            onClick = {
                                platformPlayHaptic("TICK")
                                onSelect(index)
                            },
                            role = Role.Tab,
                            selected = index == selectedIndex,
                            modifier = cellWidth(scrollable)
                                .onPlaced { cells[index] = Rect(it.positionInParent(), it.size.toSize()) }
                                .heightIn(min = 48.dp)
                                .platformClickableCursor(),
                            shape = RoundedCornerShape(24.dp),
                            color = Color.Transparent,
                            contentColor = scheme.onSurfaceVariant
                        ) { SegmentLabel(label, chosen = false, tight = !scrollable) } }
                    }
                }
                // The lens itself stays clear; the accent is in the words it shows.
                val accent = scheme.onSurface.copy(alpha = 0.09f)
                // The same words in the accent color, never seen directly: only the lens shows them.
                Row(
                    Modifier
                        .matchParentSize()
                        .clearAndSetSemantics { }
                        .alpha(0f)
                        .outset()
                        .layerBackdrop(dyed)
                        .drawBehind { drawRect(accent) }
                        .padding(Rise * 2),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompositionLocalProvider(LocalContentColor provides scheme.primary) {
                        options.forEach { label ->
                            Box(cellWidth(scrollable).heightIn(min = 48.dp), contentAlignment = Alignment.Center) { SegmentLabel(label, chosen = true, tight = !scrollable) }
                        }
                    }
                }
                if (selectedIndex in options.indices && cells.size == options.size) {
                    if (pure) {
                        Box(Modifier.gliding { cells.at(drag.value) }.then(drag.gesture))
                        LiquidLens(
                            drag = drag,
                            behind = rememberCombinedBackdrop(panel, dyed),
                            window = {
                                // Only as much as can be seen: a long row would be more than one picture may hold.
                                val last = cells[options.lastIndex]
                                last?.let { Rect(scroll.value.toFloat(), 0f, scroll.value + if (scrollable) scroll.viewportSize.toFloat() else it.right, it.bottom) }
                            },
                            place = { cells.at(it) },
                            swell = DpOffset(10.dp, 14.dp)
                        )
                    } else GlassLens(cells, drag, panel, dyed)
                }
            }
        }
    }
}

private const val scrollPadding = 12f

private fun RowScope.cellWidth(scrollable: Boolean): Modifier = if (scrollable) Modifier else Modifier.weight(1f)

/** As wide as the bold word in both rows, so that the two lie exactly on each other. */
@Composable
private fun SegmentLabel(label: String, chosen: Boolean, tight: Boolean) {
    Box(Modifier.padding(horizontal = if (tight) 6.dp else 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        if (!chosen) Text(
            label, Modifier.alpha(0f).clearAndSetSemantics { },
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = if (tight) 2 else 1, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis
        )
        Text(
            label, style = MaterialTheme.typography.labelLarge,
            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium, maxLines = if (tight) 2 else 1, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BoxScope.GlassLens(
    cells: SnapshotStateMap<Int, Rect>,
    drag: GlassDrag,
    panel: com.kyant.backdrop.backdrops.LayerBackdrop,
    dyed: com.kyant.backdrop.backdrops.LayerBackdrop
) {
    val dark = LocalLiquidGlassTokens.current.isDark
    Box(
        Modifier
            .gliding { cells.at(drag.value) }
            .then(drag.gesture)
            .drawBackdrop(
                backdrop = rememberCombinedBackdrop(panel, dyed),
                shape = { CircleShape },
                effects = { lens(12.dp.toPx() * drag.press, 18.dp.toPx() * drag.press, chromaticAberration = true) },
                highlight = { edgeHighlight(dark) },
                shadow = { Shadow(radius = 6.dp + 8.dp * drag.press, color = Color.Black.copy(alpha = 0.16f)) },
                innerShadow = { InnerShadow(radius = 8.dp * drag.press, alpha = drag.press) },
                layerBlock = {
                    val swell = (drag.scaleX - 1f) / 0.2f
                    val pull = abs(drag.velocity) / 8f
                    scaleX = (1f + 10.dp.toPx() * swell / size.width) * (1f + pull.coerceAtMost(0.10f))
                    scaleY = (1f + 14.dp.toPx() * swell / size.height) * (1f - (pull * 0.4f).coerceAtMost(0.10f))
                },
                onDrawSurface = { drawRect(Color.White.copy(alpha = 0.10f * drag.press)) }
            )
    )
}

/** Reaches out on every side, so that the lens never looks past the edge of what it shows. */
internal fun Modifier.outset(room: Dp = Rise * 2): Modifier = layout { measurable, constraints ->
    val by = room.roundToPx()
    val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth + by * 2, constraints.maxHeight + by * 2))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-by, -by) }
}

/** Lies wherever [place] says, without taking part in the layout around it. */
internal fun Modifier.gliding(place: Density.() -> Rect?): Modifier = layout { measurable, _ ->
    val now = place() ?: Rect.Zero
    val placeable = measurable.measure(Constraints.fixed(now.width.roundToInt().coerceAtLeast(0), now.height.roundToInt().coerceAtLeast(0)))
    layout(0, 0) { placeable.place(now.left.roundToInt(), now.top.roundToInt()) }
}

/** The piece of glass behind the chosen place of a list, flowing from one to the next. */
@Composable
internal fun BoxScope.GlassGlider(cells: SnapshotStateMap<Int, Rect>, target: Int, last: Int, color: Color, ink: Color) {
    val scope = rememberCoroutineScope()
    val drag = remember(scope) { GlassDrag(scope, target.toFloat(), last.toFloat(), 1.12f, onMove = {}, onStop = {}) }
    LaunchedEffect(target) { if (drag.target != target.toFloat()) drag.glideTo(target.toFloat()) }
    if (cells[target] == null) return
    Box(
        Modifier
            .align(AbsoluteAlignment.TopLeft)
            .gliding { cells.at(drag.value) }
            .liquidGlass(
                RoundedCornerShape(24.dp),
                glassTint(color, ink),
                shadowRadius = 6.dp,
                layerBlock = remember(drag) {
                    {
                        scaleX = (1f - (drag.scaleX - 1f) * 0.5f)
                        scaleY = drag.scaleY
                    }
                }
            )
    )
}
