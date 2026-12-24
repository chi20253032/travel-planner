package com.example.core.uikit

import com.example.core.designsystem.contrastRatio
import com.example.core.designsystem.MIN_TEXT_CONTRAST
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.LocalUiStyle
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow

/** What glass at this point of the tree is held in front of. */
internal val LocalGlassBackdrop = compositionLocalOf<Backdrop?> { null }

/** True when surfaces here should be drawn as refracting glass. */
@Composable
internal fun isGlassActive(): Boolean = LocalUiStyle.current.liquid && LocalGlassBackdrop.current != null

private fun glassEffects(blurRadius: Dp): BackdropEffectScope.() -> Unit = {
    // The lens cannot be deeper than half of the shape it is cut into.
    val reach = size.minDimension / 2f
    vibrancy()
    blur(blurRadius.toPx())
    lens(
        refractionHeight = minOf(18f.dp.toPx(), reach),
        refractionAmount = minOf(36f.dp.toPx(), reach * 2f),
        depthEffect = true,
        chromaticAberration = true
    )
}

private val CardGlass = glassEffects(3.dp)

/** Bars, menus and dialogs lie over text, so what is behind them is blurred more. */
private val FloatingGlass = glassEffects(10.dp)

/** Refracting glass in [shape], tinted with [tint] so text on it stays readable. */
@Composable
internal fun Modifier.liquidGlass(
    shape: CornerBasedShape,
    tint: Color,
    tintBrush: (() -> Brush)? = null,
    shadowRadius: Dp = 12.dp,
    exportTo: LayerBackdrop? = null,
    floating: Boolean = false
): Modifier {
    val backdrop = LocalGlassBackdrop.current ?: return this
    val dark = LocalLiquidGlassTokens.current.isDark
    val shapeProvider = remember(shape) { { shape as Shape } }
    val shadow = remember(shadowRadius, dark) {
        { Shadow(radius = shadowRadius, color = Color.Black.copy(alpha = if (dark) 0.30f else 0.12f)) }
    }
    val inner = remember { { InnerShadow(radius = 6.dp, alpha = 0.35f) } }
    val highlight = remember { { Highlight.Default } }
    return drawBackdrop(
        backdrop = backdrop,
        shape = shapeProvider,
        effects = if (floating) FloatingGlass else CardGlass,
        highlight = highlight,
        shadow = shadow,
        innerShadow = inner,
        exportedBackdrop = exportTo,
        onDrawSurface = remember(tint, tintBrush) {
            {
                if (tintBrush != null) drawRect(tintBrush()) else drawRect(tint)
            }
        }
    )
}

/**
 * [color] as a glass tint that [ink] can be read on: see-through where that is enough, otherwise less
 * see-through, and as a last step a shade further away from the ink.
 */
@Composable
internal fun glassTint(color: Color, ink: Color, floating: Boolean = false): Color {
    val dark = LocalLiquidGlassTokens.current.isDark
    val base = MaterialTheme.colorScheme.surface
    return remember(color, ink, floating, dark, base) {
        solveGlassTint(color, ink, base, if (floating) 0.68f else if (dark) 0.52f else 0.46f)
    }
}

internal fun solveGlassTint(color: Color, ink: Color, base: Color, start: Float): Color {
    if (color.alpha < 1f) return color.copy(alpha = color.alpha * start)
    var alpha = start
    while (alpha < 0.82f && contrastRatio(ink, color.copy(alpha = alpha).compositeOver(base)) < MIN_TEXT_CONTRAST) alpha += 0.04f
    val away = if (ink.luminance() > 0.5f) Color.Black else Color.White
    var tint = color
    var step = 0
    while (step < 20 && contrastRatio(ink, tint.copy(alpha = alpha).compositeOver(base)) < MIN_TEXT_CONTRAST) {
        step++
        tint = lerp(color, away, step / 20f)
    }
    return tint.copy(alpha = alpha)
}

/**
 * The one surface every component is built from: a Material surface, or refracting glass while the
 * Liquid Glass style is on. [nestsGlass] makes glass inside it refract this surface as well.
 */
@Composable
fun StyledSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    brush: (() -> Brush)? = null,
    nestsGlass: Boolean = false,
    floating: Boolean = false,
    content: @Composable () -> Unit
) {
    if (color.alpha > 0f && shape is CornerBasedShape && isGlassActive()) {
        GlassBox(modifier, Modifier, shape, color, contentColor, border, brush, nestsGlass, floating, content)
    } else {
        Surface(modifier, shape, if (brush != null) Color.Transparent else color, contentColor, tonalElevation, shadowElevation, border) {
            if (brush != null) Box(Modifier.drawBehind { drawRect(brush()) }, propagateMinConstraints = true) { content() } else content()
        }
    }
}

/** Clickable [StyledSurface]. */
@Composable
fun StyledSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RectangleShape,
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    brush: (() -> Brush)? = null,
    nestsGlass: Boolean = false,
    floating: Boolean = false,
    role: Role? = null,
    selected: Boolean? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val state = if (selected != null) Modifier.semantics { this.selected = selected } else Modifier
    if (color.alpha > 0f && shape is CornerBasedShape && isGlassActive()) {
        val pressed by source.collectIsPressedAsState()
        // Glass swells under the finger instead of darkening.
        val scale by animateFloatAsState(
            targetValue = if (pressed && enabled) 1.035f else 1f,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "glass_press"
        )
        GlassBox(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .then(state)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            inside = Modifier.clickable(
                interactionSource = source,
                indication = ripple(color = contentColor),
                enabled = enabled,
                role = role,
                onClick = onClick
            ),
            shape = shape,
            color = color,
            contentColor = contentColor,
            border = border,
            brush = brush,
            nestsGlass = nestsGlass,
            floating = floating,
            content = content
        )
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier.then(state).then(if (role != null) Modifier.semantics { this.role = role } else Modifier),
            enabled = enabled,
            shape = shape,
            color = if (brush != null) Color.Transparent else color,
            contentColor = contentColor,
            tonalElevation = tonalElevation,
            shadowElevation = shadowElevation,
            border = border,
            interactionSource = source
        ) {
            if (brush != null) Box(Modifier.drawBehind { drawRect(brush()) }, propagateMinConstraints = true) { content() } else content()
        }
    }
}

@Composable
private fun GlassBox(
    modifier: Modifier,
    inside: Modifier,
    shape: CornerBasedShape,
    color: Color,
    contentColor: Color,
    border: BorderStroke?,
    brush: (() -> Brush)?,
    nestsGlass: Boolean,
    floating: Boolean,
    content: @Composable () -> Unit
) {
    val exported = if (nestsGlass) rememberLayerBackdrop() else null
    val glass = Modifier.liquidGlass(
        shape = shape,
        tint = glassTint(color, contentColor, floating),
        tintBrush = brush,
        shadowRadius = if (nestsGlass) 12.dp else 5.dp,
        exportTo = exported,
        floating = floating
    )
    Box(
        modifier
            .then(glass)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .then(inside),
        propagateMinConstraints = true
    ) {
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalGlassBackdrop provides (exported ?: LocalGlassBackdrop.current),
            content = content
        )
    }
}
