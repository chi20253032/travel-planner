package com.example.core.uikit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

// Liquid Glass alone has two layers. What the app is about lies on solid plates; bars, buttons and dialogs
// are clear glass that floats above, and bends the words and pictures passing underneath.

/** The color of the plate that glass at this point lies on, or null in front of anything else. */
internal val LocalPlate = compositionLocalOf<Color?> { null }

/** True for controls that float over moving content without a surface of their own around them. */
internal val LocalFloats = staticCompositionLocalOf { false }

/** The room that floating bars take at the top; content begins below it and scrolls on beneath them. */
internal val LocalContentTop = compositionLocalOf { 0.dp }

/** The space above the first item of a screen. */
@Composable
fun contentTop(): Dp = LocalContentTop.current + 8.dp

/** A solid plate. Glass on it refracts the plate, and inside glass it is only a paler patch. */
@Composable
internal fun Plate(
    modifier: Modifier,
    inside: Modifier,
    shape: Shape,
    color: Color,
    contentColor: Color,
    brush: (() -> Brush)?,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val layer = rememberLayerBackdrop()
    val base = LocalPlate.current ?: MaterialTheme.colorScheme.surface
    val solid = color.copy(alpha = color.alpha).compositeOver(base)
    val onGlass = LocalInGlass.current && LocalPlate.current == null
    val raised = !LocalInGlass.current
    Box(
        modifier
            .then(if (layerBlock != null) Modifier.graphicsLayer(layerBlock) else Modifier)
            .then(if (raised) Modifier.shadow(7.dp, shape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.22f)) else Modifier)
            .clip(shape),
        propagateMinConstraints = true
    ) {
        Box(
            Modifier.matchParentSize().layerBackdrop(layer)
                .then(if (brush != null) Modifier.drawBehind { drawRect(brush()) } else Modifier.background(if (onGlass) solid.copy(alpha = 0.62f) else solid))
        )
        Box(inside, propagateMinConstraints = true) {
            CompositionLocalProvider(
                LocalContentColor provides contentColor,
                LocalGlassBackdrop provides layer,
                LocalInGlass provides true,
                LocalFloats provides false,
                LocalPlate provides solid,
                content = content
            )
        }
    }
}

/** Controls lying on a picture: in Liquid Glass they are clear, and the [picture] bends at their rims. */
@Composable
fun BoxScope.OverPicture(picture: @Composable BoxScope.() -> Unit, content: @Composable BoxScope.() -> Unit) {
    if (!isPureGlass()) {
        picture()
        content()
        return
    }
    val layer = rememberLayerBackdrop()
    Box(Modifier.matchParentSize().layerBackdrop(layer), content = picture)
    val scope = this
    CompositionLocalProvider(LocalGlassBackdrop provides layer, LocalPlate provides null, LocalFloats provides true, LocalInGlass provides false) {
        scope.content()
    }
}

/**
 * A screen with choices above its content. They stand on a card of their own, or, in Liquid Glass, float
 * as glass while the content passes underneath.
 */
@Composable
fun HeaderedScreen(modifier: Modifier, header: @Composable ColumnScope.() -> Unit, body: @Composable ColumnScope.() -> Unit) {
    val edge = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)
    if (!isPureGlass()) {
        Column(modifier.fillMaxSize()) {
            Box(Modifier.padding(edge)) { LiquidGlassCard(cornerRadius = 28.dp, content = header) }
            body()
        }
        return
    }
    val top = LocalContentTop.current
    val density = LocalDensity.current
    var height by remember { mutableStateOf(74.dp) }
    GlassContentScope(
        modifier.fillMaxSize(),
        bars = {
            CompositionLocalProvider(LocalFloats provides true, LocalInGlass provides false, LocalPlate provides null) {
                Column(
                    Modifier.align(Alignment.TopCenter).padding(top = top)
                        .onSizeChanged { height = with(density) { it.height.toDp() } }.padding(edge),
                    content = header
                )
            }
        }
    ) { recorded ->
        CompositionLocalProvider(LocalContentTop provides top + height) {
            Column(recorded.fillMaxSize(), content = body)
        }
    }
}

/**
 * Content passes visibly under floating glass, and only fades out where the system draws its own clock and
 * buttons. [top] and [bottom] are where the bars end.
 */
internal fun Modifier.fadeAtEdges(top: Dp, bottom: Dp): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        if (top > 0.dp) drawRect(
            Brush.verticalGradient(0f to Color.Transparent, 0.35f to Color.Black.copy(alpha = 0.35f), 1f to Color.Black, startY = 0f, endY = top.toPx()),
            size = size.copy(height = top.toPx()), blendMode = BlendMode.DstIn
        )
        if (bottom > 0.dp) {
            val from = size.height - bottom.toPx()
            drawRect(
                Brush.verticalGradient(0f to Color.Black, 0.55f to Color.Black.copy(alpha = 0.8f), 1f to Color.Transparent, startY = from, endY = size.height),
                topLeft = androidx.compose.ui.geometry.Offset(0f, from), size = size.copy(height = bottom.toPx()), blendMode = BlendMode.DstIn
            )
        }
    }
