package com.example.core.uikit

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.BlurEffect
import com.example.core.designsystem.LocalLiquidGlassTokens
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Liquid Glass alone is glass all the way: cards are clear glass in front of the wallpaper, and bars, buttons
// and dialogs float above them and bend the cards. Inside a piece of glass, what only shows something is a
// hollow in it, and what can be pressed is a tinted drop on it.

/** True for controls that float over moving content without a surface of their own around them. */
internal val LocalFloats = staticCompositionLocalOf { false }

/** True in front of a picture, which may be of any brightness anywhere. */
internal val LocalOnPicture = staticCompositionLocalOf { false }

/** The room that floating bars take at the top; content begins below it and scrolls on beneath them. */
internal val LocalContentTop = compositionLocalOf { 0.dp }

/** The space above the first item of a screen. */
@Composable
fun contentTop(): Dp = LocalContentTop.current + 8.dp

/** A hollow in the glass around it, washed with [color]: its upper rim lies in shadow and the lower one is lit. */
internal fun Modifier.hollow(shape: Shape, color: Color, dark: Boolean, brush: (() -> Brush)? = null, glow: () -> Color = { Color.Transparent }): Modifier =
    clip(shape).drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = Path().apply { addOutline(outline) }
        val line = 1.dp.toPx()
        val shade = Brush.verticalGradient(
            0f to Color.Black.copy(alpha = if (dark) 0.34f else 0.15f), 0.45f to Color.Transparent, 0.6f to Color.Transparent,
            1f to Color.White.copy(alpha = if (dark) 0.26f else 0.85f)
        )
        val inner = Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = if (dark) 0.16f else 0.05f), Color.Transparent), 0f, minOf(9.dp.toPx(), size.height * 0.4f).coerceAtLeast(1f)
        )
        val bloom = obtainGraphicsLayer().apply { renderEffect = BlurEffect(line * 7f, line * 7f, TileMode.Decal) }
        onDrawWithContent {
            if (brush != null) drawPath(path, brush()) else drawPath(path, color)
            drawPath(path, inner)
            val shine = glow()
            if (shine.alpha > 0.004f) {
                // Light gathers along the rim while something is written here.
                drawPath(path, shine.copy(alpha = shine.alpha * 0.08f))
                bloom.record { drawPath(path, shine.copy(alpha = shine.alpha * 0.85f), style = Stroke(line * 9f)) }
                drawLayer(bloom)
                drawPath(path, shine, style = Stroke(line * 2.4f))
            }
            drawContent()
            drawPath(path, shade, style = Stroke(line * 2f))
        }
    }

/** A surface that only shows something, inside glass. */
@Composable
internal fun Hollow(modifier: Modifier, shape: Shape, color: Color, contentColor: Color, brush: (() -> Brush)?, content: @Composable () -> Unit) {
    val dark = LocalLiquidGlassTokens.current.isDark
    Box(modifier.hollow(shape, glassTint(color, contentColor), dark, brush), propagateMinConstraints = true) {
        CompositionLocalProvider(LocalContentColor provides contentColor, LocalInGlass provides true, LocalFloats provides false, content = content)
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
    val layer = rememberStageLayer()
    val host = LocalOverlayHost.current
    DisposableEffect(host, layer) {
        host?.mirrored?.add(layer)
        onDispose { host?.mirrored?.remove(layer) }
    }
    Box(Modifier.matchParentSize().stageLayer(layer), content = picture)
    val scope = this
    CompositionLocalProvider(LocalGlassBackdrop provides layer, LocalWallpaperLight provides null, LocalOnPicture provides true, LocalFloats provides true, LocalInGlass provides false) {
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
            CompositionLocalProvider(LocalFloats provides true, LocalInGlass provides false) {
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
