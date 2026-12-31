package com.example.core.uikit

import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.BoxScope
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable as Swing
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh
import androidx.compose.ui.graphics.drawscope.translate
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.shadow.InnerShadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.util.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.pow
import kotlin.math.abs
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import androidx.compose.animation.core.spring
import androidx.compose.animation.Animatable
import androidx.compose.runtime.SideEffect
import com.kyant.backdrop.highlight.HighlightStyle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.GraphicsLayerScope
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
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow

/** What glass at this point of the tree is held in front of. */
internal val LocalGlassBackdrop = compositionLocalOf<Backdrop?> { null }

/** True when surfaces here should be drawn as refracting glass. */
@Composable
internal fun isGlassActive(): Boolean = LocalUiStyle.current.liquid && LocalGlassBackdrop.current != null

private fun glassEffects(blurRadius: Dp, height: Dp, amount: Dp, deep: Boolean, vivid: Boolean = true, bySize: Boolean = false, thickness: () -> Float = { 1f }, grown: () -> Float = { 1f }): BackdropEffectScope.() -> Unit = {
    val g = grown()
    // A large piece is thicker than a small one, and one that is pressed gets thin.
    val large = ((size.minDimension - 40.dp.toPx()) / 200.dp.toPx()).coerceIn(0f, 1f)
    val swollen = thickness()
    // The rim of a pane reaches deep; a drop is all curve, and bends strongly on a short way.
    val thick = if (!bySize) 1f else lerp(0.85f, 1.7f, large) * swollen
    val curved = if (!bySize) 1f else lerp(1.15f, 1.75f, large) * swollen
    // On something small the lens leaves the middle clear, where the text is.
    val reach = size.minDimension / 2f
    if (vivid) vibrancy()
    if (blurRadius > 0.dp) blur(blurRadius.toPx() * g)
    lens(
        refractionHeight = minOf(height.toPx() * thick, reach / 2f) * g,
        refractionAmount = minOf(amount.toPx() * curved, reach) * g,
        depthEffect = deep,
        chromaticAberration = true
    )
}

/** Clear glass: what is behind stays sharp, and only the rim bends it. Blur is kept for glass over text. */
private val CardGlass = glassEffects(0.dp, 30.dp, 64.dp, false)

/** The same in front of what is frosted already: the body is calm, and all the bending is at the thick rim. */
private val FrostedGlass = glassEffects(0.dp, 26.dp, 72.dp, false)

/** Glass on glass: its background has had its colors lifted once already. */
private val NestedGlass = glassEffects(0.dp, 18.dp, 40.dp, false, vivid = false)
private val FloatingGlass = glassEffects(4.dp, 24.dp, 48.dp, false)

/** The hairline of light on two opposite corners that a cut edge shows. */
internal fun edgeHighlight(dark: Boolean, angle: Float = 45f): Highlight = Highlight(
    alpha = if (dark) 0.75f else 0.90f,
    style = HighlightStyle.Default(angle = angle, falloff = 1.6f)
)

/** A thicker, brighter edge for a large pane, which light runs along. */
private fun paneHighlight(dark: Boolean, angle: Float): Highlight = Highlight(
    width = 1.4.dp,
    blurRadius = 0.5.dp,
    // At night only the rim is lit, quietly and in a narrower arc.
    alpha = if (dark) 0.92f else 1f,
    style = HighlightStyle.Default(angle = angle, falloff = if (dark) 1.8f else 1.2f)
)

/** Keeps what was last made, for as long as it is asked for the same. */
private class Latest<K : Any, V : Any>(private val make: (K) -> V) {
    private var key: K? = null
    private var made: V? = null
    operator fun get(of: K): V = made?.takeIf { key == of } ?: make(of).also { key = of; made = it }
}

/** Light caught inside the thickness of the glass, all along its rim. */
private fun paneGlow(dark: Boolean) = InnerShadow(
    radius = 14.dp, offset = DpOffset.Zero, color = Color.White.copy(alpha = if (dark) 0.13f else 0.70f)
)

/** The light that gathers inside colored glass, along the rim that is turned away from the light. */
private fun gathered(angle: Float): InnerShadow {
    val away = angle * 0.017453292f
    return InnerShadow(radius = 5.dp, offset = DpOffset(-2.dp * cos(away), -2.5.dp * sin(away)), color = Color.White.copy(alpha = 0.42f))
}

/** True where a lens of its own comes to what is pressed. */
internal val LocalQuietPress = staticCompositionLocalOf { false }

/** True inside any glass: plain icons there need no glass of their own. */
internal val LocalInGlass = staticCompositionLocalOf { false }

/** How far an opening overlay has turned from clear air into glass, 0 to 1. */
internal val LocalGlassGrowth = staticCompositionLocalOf<() -> Float> { { 1f } }

/** The same for a card that has just come onto the screen, or null for one that has been there. */
internal val LocalGlassForming = staticCompositionLocalOf<(() -> Float)?> { null }

/** True for what an overlay draws: it lies over a whole screen of text. */
internal val LocalInOverlay = staticCompositionLocalOf { false }

/** Moves the light below a card for a moment when the card is touched. */
private class GlassTide {
    private val way = Swing(0f, 0.001f)
    val flow: () -> Float = { way.value }
    val touched: Modifier = Modifier.pointerInput(this) {
        coroutineScope {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                launch {
                    // The water sways, and lies again as it did before.
                    way.animateTo(1.5f, tween(620, easing = SPREADS))
                    way.animateTo(0f, spring(0.55f, 22f, 0.004f))
                }
            }
        }
    }
}

/** Where a card lies, read only while something moves. */
internal class GlassPlace {
    private var at: LayoutCoordinates? = null
    val watch: Modifier = Modifier.onGloballyPositioned { at = it }
    val here: LayoutCoordinates? get() = at?.takeIf { it.isAttached }
    fun middle(stage: LayoutCoordinates?): Float {
        val here = at?.takeIf { it.isAttached } ?: return 0f
        val root = stage?.takeIf { it.isAttached } ?: return 0f
        return root.localPositionOf(here, Offset(0f, here.size.height / 2f)).y
    }
}

/** A pool of light inside a pane. It runs to the lower side when the phone is tilted, and sloshes when the pane is scrolled. */
private class GlassWater(dark: Boolean, sky: GlassSky) {
    private val pool = Latest<Float, Brush> { Brush.radialGradient(*fading(sky.on(Color.White, 0.55f).copy(alpha = if (dark) 0.05f else 0.24f)), center = Offset.Zero, radius = it) }

    fun DrawScope.draw(angle: Float, pull: Float) {
        val a = angle * 0.017453292f
        val high = minOf(size.height, 260.dp.toPx())
        val x = size.width * (0.5f - 0.46f * cos(a))
        val y = high * (0.62f - 0.34f * sin(a) + 0.55f * pull)
        translate(x, y) { drawRect(pool[size.width * 0.62f], Offset(-x, -y), size) }
    }
}

/** [of] behind glass that [layerBlock] stretches as a whole, edges and all: what is seen through it stays as it is. */
private class Unstretched(private val of: Backdrop, private val layerBlock: GraphicsLayerScope.() -> Unit) : Backdrop {
    override val isCoordinatesDependent get() = of.isCoordinatesDependent
    override fun DrawScope.drawBackdrop(density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?) =
        with(of) { drawBackdrop(density, coordinates, this@Unstretched.layerBlock) }
}

/**
 * The water in a card. At rest it cannot be seen; a scroll throws it against the wall, and it swings back late and
 * more than once. A tilt of the phone sets it aslant until it has found its level again. Cards that are further from the finger are behind in their swing.
 */
@Composable
private fun BoxScope.CardWater(lies: GlassPlace, host: OverlayHostState?) {
    val sway = LocalScrollSway.current
    val light = LocalGlassLight.current
    val flow = LocalFlowingLight.current
    val dark = LocalLiquidGlassTokens.current.isDark
    val sky = LocalGlassSky.current
    Box(
        Modifier.matchParentSize().movesAlone().drawWithCache {
            val surface = Path()
            val line = Stroke(1.6.dp.toPx())
            val white = sky.on(Color.White, 0.55f)
            val high = minOf(size.height * 0.46f, 120.dp.toPx())
            onDrawBehind {
                val by = sway()
                val aslant = slosh(light(), flow())
                val much = maxOf(abs(by), abs(aslant)).coerceAtMost(1f)
                if (much < 0.012f || size.width < 2f) return@onDrawBehind
                val far = if (host == null) 0f else (lies.middle(host.origin) - host.finger.y) / 300.dp.toPx()
                val top = size.height - high * (0.62f + 0.38f * by)
                val wave = minOf(size.height * 0.10f, 13.dp.toPx()) * (by + 0.35f * aslant)
                val slope = minOf(high * 0.62f, size.width * 0.16f) * aslant
                fun at(x: Float): Float {
                    val t = x / size.width
                    return top + wave * (sin(t * 5.4f + far * 1.7f + by * 2.6f) + 0.45f * sin(t * 11f - far - by * 4f)) + (wave * 1.4f + slope) * (t - 0.5f)
                }
                surface.rewind()
                surface.moveTo(0f, at(0f))
                for (i in 1..24) surface.lineTo(size.width * i / 24f, at(size.width * i / 24f))
                drawPath(surface, white.copy(alpha = (if (dark) 0.30f else 0.85f) * much), style = line)
                surface.lineTo(size.width, size.height)
                surface.lineTo(0f, size.height)
                surface.close()
                drawPath(surface, Brush.verticalGradient(*fading(white.copy(alpha = (if (dark) 0.055f else 0.34f) * much)), startY = top - abs(wave) - abs(slope) * 0.5f, endY = size.height + 1f))
            }
        }
    )
}

/** Refracting glass in [shape], tinted with [tint] so text on it stays readable. */
@Composable
internal fun Modifier.liquidGlass(
    shape: CornerBasedShape,
    tint: Color,
    tintBrush: (() -> Brush)? = null,
    shadowRadius: Dp = 12.dp,
    exportTo: LayerBackdrop? = null,
    tide: (() -> Float)? = null,
    floating: Boolean = false,
    adaptive: (() -> Color)? = null,
    touch: GlassTouch? = null,
    dye: GlassDye? = null,
    member: GlassGroup.Member? = null,
    ink: Color = Color.Unspecified,
    rim: GlassRim? = null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null
): Modifier {
    val backdrop = LocalGlassBackdrop.current ?: return this
    val dark = LocalLiquidGlassTokens.current.isDark
    val frost = LocalFrost.current?.takeIf { it.of === backdrop && !floating && !LocalInGlass.current }
    // Panes and bars are thick; small drops inside a pane keep their fine edge.
    val thick = isPureGlass() && !LocalInGlass.current && (frost != null || floating)
    val shapeProvider = remember(shape) { { shape as Shape } }
    val light = if (floating && !LocalInOverlay.current) LocalFloatingLight.current else LocalGlassLight.current
    val pure = isPureGlass()
    val shadow = remember(shadowRadius, dark, pure, touch, member, light) {
        {
            val p = if (pure) touch?.pressed?.coerceIn(0f, 1f) ?: 0f else 0f
            val color = member?.dyed
            // Light that has passed through colored glass gathers below it, on the side away from where it comes from.
            if (color != null) {
                val away = light() * 0.017453292f
                Shadow(
                    radius = 9.dp + 7.dp * p, offset = DpOffset(3.dp * cos(away), 4.dp * sin(away)),
                    color = color.copy(alpha = (if (dark) 0.42f else 0.34f) + 0.14f * p)
                )
            } else Shadow(radius = shadowRadius * (1f + 0.6f * p), color = Color.Black.copy(alpha = (if (dark) 0.30f else 0.12f) + 0.06f * p))
        }
    }
    val highlight = remember(dark, light, thick) {
        val shine = Latest<Float, Highlight> { if (thick) paneHighlight(dark, it) else edgeHighlight(dark, it) };
        { shine[light()] }
    }
    val glow = remember(dark, thick) { if (thick) paneGlow(dark) else null }
    val flow = LocalFlowingLight.current
    val pulled = LocalScrollPull.current
    val growth = LocalGlassGrowth.current
    val dialogGlass = remember(growth) { glassEffects(16.dp, 24.dp, 48.dp, true, grown = growth) }
    // A card that has just appeared turns from clear air into glass: its rim starts to bend the light.
    val formed = LocalGlassForming.current
    val formingGlass = remember(formed) { formed?.let { glassEffects(0.dp, 26.dp, 72.dp, false, grown = it) } }
    val inGlass = LocalInGlass.current
    val frosted = frost != null
    val pureGlass = remember(touch, formed, inGlass, frosted, floating) {
        val thickness = { touch?.thickness ?: 1f }
        when {
            floating -> glassEffects(4.dp, 24.dp, 48.dp, false, bySize = true, thickness = thickness)
            inGlass -> glassEffects(0.dp, 18.dp, 40.dp, false, vivid = false, bySize = true, thickness = thickness)
            frosted || formed != null -> glassEffects(0.dp, 26.dp, 72.dp, false, bySize = true, thickness = thickness, grown = formed ?: { 1f })
            else -> glassEffects(0.dp, 30.dp, 64.dp, false, bySize = true, thickness = thickness)
        }
    }
    val rest = if (pure && !(floating && LocalInOverlay.current)) pureGlass else if (!floating) (if (LocalInGlass.current) NestedGlass else formingGlass ?: if (frost != null) FrostedGlass else CardGlass) else if (LocalInOverlay.current) dialogGlass else FloatingGlass
    // Light that went through a pane falls into the middle of its shadow, and brings the color of the wallpaper along.
    val sky = if (pure) LocalGlassSky.current else GlassSky.NONE
    val through = if (pure && frost != null) rememberGlassPalette().first().let { sky.on(lerp(it, Color.White, if (dark) 0.10f else 0.62f), if (dark) 0.25f else 0.5f) } else Color.Unspecified
    val passing = remember(through, dark, light, tide) {
        if (through == Color.Unspecified) null else {
            val shine = Latest<Pair<Float, Float>, PassedLight> { (angle, moved) ->
                val away = angle * 0.017453292f
                PassedLight(through.copy(alpha = if (dark) 0.30f else 0.75f), DpOffset(2.5.dp * cos(away), 8.5.dp * sin(away)), 4.5.dp, angle * 0.05f + moved)
            };
            // Steps too small to see are not worth painting it anew.
            { shine[light() to ((tide?.invoke() ?: 0f) * 40f).roundToInt() / 40f] }
        }
    }
    val gathers = remember(glow, member, light) { if (glow != null) ({ glow }) else if (member != null) ({ member.dyed?.let { gathered(light()) } }) else null }
    val seen = (frost?.blurred ?: backdrop).let { remember(it, layerBlock) { if (layerBlock == null) it else Unstretched(it, layerBlock) } }
    return (if (layerBlock != null) graphicsLayer(layerBlock) else this).glassEdges(shapeProvider, shadow, highlight, gathers, passing, rim, prism = thick).drawPlainBackdrop(
        backdrop = seen,
        shape = shapeProvider,
        effects = if (touch == null) rest else remember(rest, touch) { {
            rest()
            touch.ripple(this)
        } },
        exportedBackdrop = exportTo,
        onDrawSurface = remember(tint, tintBrush, adaptive, frost != null, dark, touch, dye, member, ink, flow, pulled, sky) {
            val water = GlassWater(dark, sky)
            val fromAbove = Latest<Float, Brush> { Brush.verticalGradient(*fading(sky.on(Color.White, 0.55f).copy(alpha = if (dark) 0.045f else 0.20f)), endY = it) };
            {
                if (tintBrush != null) drawRect(tintBrush()) else (adaptive?.invoke() ?: tint).let { if (dye != null) dye.draw(this, it, touch?.touched) else drawRect(it) }
                if (member != null) member.group.bleed(this, member, ink)
                // The pane is lit from above.
                if (frost != null) drawRect(fromAbove[minOf(size.height, 130.dp.toPx())])
                if (pure && frost != null) with(water) { draw(flow(), pulled()) }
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
    val tokens = LocalLiquidGlassTokens.current
    val palette = rememberGlassPalette()
    val scheme = MaterialTheme.colorScheme
    val inGlass = LocalInGlass.current
    // Inside a card the glass around has already taken the edge off what is behind.
    val behind = remember(palette, inGlass, scheme.surface) {
        if (inGlass) palette.map { scheme.surface.copy(alpha = 0.36f).compositeOver(it) } else palette
    }
    val start = when {
        // Colored glass, for the actions that matter, is deeply dyed.
        contrastRatio(color.copy(alpha = 1f), scheme.surface) >= 3f || isPureGlass() && isDyed(color, ink) -> if (isPureGlass()) DEEP else 0.80f
        isPureGlass() && !floating -> if (inGlass) 0.22f else CLEAR
        floating && LocalInOverlay.current -> if (tokens.isDark) 0.50f else 0.60f
        floating -> 0.38f
        inGlass -> 0.34f
        else -> 0.36f
    }
    // Quieter text in the variant color stands on neutral glass as well, so its main ink needs room to spare.
    val contrast = if (ink == scheme.onSurface) (if (floating || isPureGlass()) 7f else 9f) else MIN_TEXT_CONTRAST
    val deep = start == DEEP
    return remember(color, ink, behind, start, contrast, tokens.isDark) { (if (deep) solveDye(color, ink, behind, contrast, tokens.isDark) else null) ?: solveGlassTint(color, ink, behind, start, contrast) }
}

@Composable
internal fun rememberGlassPalette(): List<Color> {
    val tokens = LocalLiquidGlassTokens.current
    val picture = LocalOnPicture.current && LocalUiStyle.current.pureLiquid
    val map = LocalOnMap.current
    return remember(tokens, picture, map) { if (map) listOf(gray(0.30f), gray(0.93f)) else if (picture) listOf(gray(0.02f), gray(0.55f)) else glassPalette(tokens) }
}

/** True for glass that lies on a map, which is as light by night as it is by day. */
internal val LocalOnMap = staticCompositionLocalOf { false }

/** The least that a card is tinted with: just enough to stand out as a piece of its own. */
private const val CLEAR = 0.16f

/** A tint that is only as strong as the part of the wallpaper it lies in front of asks for. */
internal class AdaptiveTint(private val scope: CoroutineScope, first: Color, private val light: WallpaperLight, private val solve: (low: Float, high: Float) -> Color) {
    private val now = Animatable(first)
    private var solved: Color? = null

    /** What has been solved already: a scrolling card passes the same few brightnesses again and again. */
    private val known = HashMap<Long, Color>()
    val color: () -> Color = { now.value }

    val place: Modifier = Modifier.onGloballyPositioned { at ->
        val behind = light.behind(at) ?: return@onGloballyPositioned
        val low = behind.start
        val high = behind.endInclusive
        val target = known.getOrPut((low.toRawBits().toLong() shl 32) or (high.toRawBits().toLong() and 0xFFFFFFFFL)) { solve(low, high) }
        if (target == solved) return@onGloballyPositioned
        val first = solved == null
        solved = target
        scope.launch { if (first) now.snapTo(target) else now.animateTo(target, spring(1f, 220f)) }
    }
}

@Composable
private fun rememberAdaptiveTint(color: Color, ink: Color, floating: Boolean, first: Color): AdaptiveTint? {
    val light = LocalWallpaperLight.current ?: return null
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    // Once the wallpaper is measured, everything looks again at what it lies in front of.
    val measured = light.cells
    val dyed = contrastRatio(color.copy(alpha = 1f), scheme.surface) >= 3f || isDyed(color, ink)
    val dark = LocalLiquidGlassTokens.current.isDark
    val start = if (dyed) DEEP else if (floating) 0.30f else CLEAR
    val contrast = if (ink == scheme.onSurface) 7f else MIN_TEXT_CONTRAST
    return remember(light, measured, color, ink, start, contrast, first, dark) {
        AdaptiveTint(scope, first, light) { low, high ->
            val behind = listOf(gray(low), gray(high));
            (if (dyed) solveDye(color, ink, behind, contrast, dark) else null) ?: solveGlassTint(color, ink, behind, start, contrast, 0.01f)
        }
    }
}

/** A gray with this luminance. */
fun gray(luminance: Float): Color {
    val l = luminance.coerceIn(0f, 1f)
    val v = if (l <= 0.0031308f) l * 12.92f else 1.055f * l.pow(1f / 2.4f) - 0.055f
    return Color(v, v, v)
}

/** The thinnest tint, from [start] on, that [ink] can be read on in front of every color of [behind]. */
fun solveGlassTint(color: Color, ink: Color, behind: List<Color>, start: Float, contrast: Float = MIN_TEXT_CONTRAST, step: Float = 0.04f): Color {
    if (color.alpha < 1f) return color.copy(alpha = color.alpha * start)
    fun reads(tint: Color) = behind.all { contrastRatio(ink, tint.compositeOver(it)) >= contrast }
    var alpha = start
    while (alpha < 0.84f && !reads(color.copy(alpha = alpha))) alpha += step
    val away = if (ink.luminance() > 0.5f) Color.Black else Color.White
    var tint = color
    var shift = 0
    while (shift < 20 && !reads(tint.copy(alpha = alpha))) {
        shift++
        tint = lerp(color, away, shift / 20f)
    }
    return tint.copy(alpha = alpha)
}

/**
 * A panel set into a card: a flat wash of [color] with a line around it, or, in Liquid Glass, a piece of
 * glass of its own in the same hue.
 */
@Composable
fun Modifier.insetPanel(
    shape: Shape,
    color: Color,
    border: Color? = null,
    borderWidth: Dp = 1.dp,
    onClick: (() -> Unit)? = null
): Modifier {
    val touch = if (onClick != null && isPureGlass()) {
        val scope = rememberCoroutineScope()
        remember(scope) { GlassTouch(scope, waves = true) }
    } else null
    val press = when {
        onClick == null -> Modifier
        touch != null -> Modifier.clickable(interactionSource = null, indication = null, onClick = onClick).then(touch.glow).then(touch.gesture).then(touch.afloat)
        else -> Modifier.clickable(onClick = onClick)
    }
    if (isPureGlass()) {
        // A hollow in the glass it lies on, with a line only where it marks what is chosen.
        return (if (touch != null) graphicsLayer(touch.stretch) else this).hollow(shape, color, LocalLiquidGlassTokens.current.isDark)
            .then(if (border != null && borderWidth > 1.dp) Modifier.border(borderWidth, border, shape) else Modifier)
            .then(press)
    }
    if (shape is CornerBasedShape && isGlassActive()) {
        val scheme = MaterialTheme.colorScheme
        val hue = color.copy(alpha = (color.alpha * 2.2f).coerceAtMost(0.8f)).compositeOver(scheme.surfaceContainerLowest)
        return liquidGlass(shape, glassTint(hue, scheme.onSurface), shadowRadius = 5.dp, layerBlock = touch?.stretch)
            // A thicker line marks what is chosen, and that has to stay.
            .then(if (border != null && borderWidth > 1.dp) Modifier.border(borderWidth, border, shape) else Modifier)
            .clip(shape)
            .then(press)
    }
    return clip(shape).background(color).then(if (border != null) Modifier.border(borderWidth, border, shape) else Modifier).then(press)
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
    val floats = floating || LocalFloats.current
    if (color.alpha > 0f && !floats && isPureGlass() && (LocalInGlass.current || shape !is CornerBasedShape)) {
        Hollow(modifier, shape, color, contentColor, brush, content)
    } else if (color.alpha > 0f && shape is CornerBasedShape && isGlassActive()) {
        GlassBox(modifier, Modifier, shape, color, contentColor, brush, nestsGlass, floats, content = content)
    } else {
        Surface(modifier, shape, if (brush != null) Color.Transparent else color, contentColor, tonalElevation, shadowElevation, border) {
            if (brush != null) Box(Modifier.movesAlone().drawBehind { drawRect(brush()) }, propagateMinConstraints = true) { content() } else content()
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
    val floats = floating || LocalFloats.current
    if (color.alpha > 0f && shape is CornerBasedShape && isGlassActive()) {
        val scope = rememberCoroutineScope()
        val pure = isPureGlass()
        val touch = remember(scope, pure) { GlassTouch(scope, waves = pure) }
        GlassBox(
            modifier = modifier.minimumInteractiveComponentSize().then(state),
            inside = Modifier.clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = role,
                onClick = onClick
            ).then(if (enabled) touch.glow.then(touch.gesture).then(touch.afloat) else Modifier),
            touch = touch.takeIf { enabled },
            layerBlock = if (enabled) touch.stretch else null,
            shape = shape,
            color = color,
            contentColor = contentColor,
            brush = brush,
            nestsGlass = nestsGlass,
            floating = floats,
            content = content
        )
    } else if (color.alpha == 0f && shape is CornerBasedShape && isGlassActive()) {
        // No glass of its own, but it lights up and gives way like the glass it lies on.
        val scope = rememberCoroutineScope()
        val quiet = LocalQuietPress.current
        val pure = isPureGlass()
        val touch = remember(scope, quiet, pure) { GlassTouch(scope, quiet, pure) }
        Box(
            modifier.minimumInteractiveComponentSize().then(state)
                .graphicsLayer { if (enabled) touch.stretch(this) }
                .clip(shape)
                .clickable(interactionSource = source, indication = null, enabled = enabled, role = role, onClick = onClick)
                .then(if (enabled) touch.glow.then(touch.gesture).then(touch.afloat) else Modifier),
            propagateMinConstraints = true
        ) { CompositionLocalProvider(LocalContentColor provides contentColor, content = content) }
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier.then(state).then(if (role != null) Modifier.semantics { this.role = role } else Modifier)
                .then(if (LocalUiStyle.current.solidBlend) Modifier.growsInto() else Modifier),
            enabled = enabled,
            shape = shape,
            color = if (brush != null) Color.Transparent else color,
            contentColor = contentColor,
            tonalElevation = tonalElevation,
            shadowElevation = shadowElevation,
            border = border,
            interactionSource = source
        ) {
            if (brush != null) Box(Modifier.movesAlone().drawBehind { drawRect(brush()) }, propagateMinConstraints = true) { content() } else content()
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
    brush: (() -> Brush)?,
    nestsGlass: Boolean,
    floating: Boolean,
    touch: GlassTouch? = null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val exported = if (nestsGlass) rememberLayerBackdrop() else null
    val pure = isPureGlass()
    val night = if (pure && brush == null && LocalLiquidGlassTokens.current.isDark) nightDye(color, contentColor) else null
    @Suppress("NAME_SHADOWING") val color = night ?: color
    @Suppress("NAME_SHADOWING") val contentColor = if (night != null) Color.White else contentColor
    val tint = glassTint(color, contentColor, floating)
    val dye = if (pure && brush == null) rememberDye(color, contentColor) else null
    val around = LocalGlassGroup.current.takeIf { pure && LocalInGlass.current && touch != null && brush == null }
    val member = remember(around, touch) { if (around != null && touch != null) GlassGroup.Member(touch, around) else null }
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    if (member != null && around != null) {
        SideEffect {
            member.tint = tint
            member.dyed = color.takeIf { it.alpha > 0.6f && (contrastRatio(it.copy(alpha = 1f), scheme.surface) >= 3f || isDyed(it, contentColor)) }
        }
        DisposableEffect(around, member) {
            around.add(member)
            member.touch.onPress = { around.pressed(member, with(density) { 26.dp.toPx() }) }
            onDispose {
                member.touch.onPress = null
                around.remove(member)
            }
        }
    }
    val group = remember(pure, nestsGlass, floating) { if (pure && (nestsGlass || floating)) GlassGroup() else null }
    val morph = LocalGlassMorph.current?.takeIf { floating && !LocalInGlass.current }
    if (morph != null) SideEffect {
        morph.shape = shape
        morph.tint = tint
    }
    val adaptive = if (isPureGlass() && !LocalInGlass.current && morph == null && brush == null) rememberAdaptiveTint(color, contentColor, floating, tint) else null
    val pull = LocalScrollPull.current
    val formed = LocalGlassForming.current.takeIf { nestsGlass && !floating }
    val host = LocalOverlayHost.current
    val card = pure && nestsGlass && !LocalInGlass.current && !floating && !LocalInOverlay.current
    val lies = remember { GlassPlace() }
    val tide = remember(card) { if (card) GlassTide() else null }
    val moving: (GraphicsLayerScope.() -> Unit)? = if (!isPureGlass() || LocalInGlass.current || floating) layerBlock else remember(layerBlock, pull, formed, host, card) {
        {
            layerBlock?.invoke(this)
            // Cards are drawn out a little by a quick scroll, and swell up when they first appear.
            val by = pull()
            scaleY *= 1f + 0.022f * abs(by)
            scaleX *= 1f - 0.012f * abs(by)
            // They hang together like drops on a thread: the further from the finger, the later they follow.
            if (card && by != 0f && host != null) translationY -= 16.dp.toPx() * by * tanh(abs(lies.middle(host.origin) - host.finger.y) / 420.dp.toPx())
            if (formed != null) {
                val born = lerp(0.86f, 1f, formed().coerceIn(0f, 1.2f))
                scaleX *= born
                scaleY *= born
            }
        }
    }
    val rim = remember(exported, pure) { if (exported != null && pure) GlassRim() else null }
    val glass = Modifier.liquidGlass(
        shape = shape,
        tint = tint,
        tintBrush = brush,
        // Close to a plate the shadow is tight, and a scrolling row does not cut it off.
        shadowRadius = if (nestsGlass) 20.dp else if (isPureGlass() && LocalInGlass.current) 2.dp else 5.dp,
        exportTo = exported,
        tide = tide?.flow,
        floating = floating,
        adaptive = adaptive?.color,
        touch = touch.takeIf { pure },
        dye = dye,
        member = member,
        ink = contentColor,
        rim = rim,
        layerBlock = moving
    )
    Box(
        modifier
            .then(adaptive?.place ?: Modifier)
            .then(if (card) lies.watch else Modifier)
            .then(tide?.touched ?: Modifier)
            .then(
                if (member != null && around != null) Modifier.onGloballyPositioned {
                    member.corner = shape.topStart.toPx(Size(it.size.width.toFloat(), it.size.height.toFloat()), density)
                    around.placed(member, it)
                } else Modifier
            )
            // The glass of an overlay is drawn below it by [GooGlass].
            .then(if (morph != null) morph.around.clip(shape) else glass)
            .then(morph?.inside ?: Modifier)
            .then(inside)
            .then(dye?.words(touch) ?: Modifier)
            .then(if (card && group != null) Modifier.mirrors(shape, group, lies, host) else Modifier),
        propagateMinConstraints = true
    ) {
        // Glass on this glass bends its lit rim as well.
        val rimmed = if (rim != null && exported != null) rememberCombinedBackdrop(exported, rim) else exported
        val under = morph?.exported ?: rimmed.takeIf { morph == null } ?: LocalGlassBackdrop.current
        if (card) CardWater(lies, host)
        if (group != null) GlassNecks(group, under)
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalGlassBackdrop provides under,
            LocalGlassGroup provides (group ?: LocalGlassGroup.current),
            LocalInGlass provides true,
            LocalFloats provides false,
            content = content
        )
    }
}

/** Floating glass dyed with a gradient of its own, which [ink] stays readable on. */
@Composable
internal fun Modifier.glassHero(shape: CornerBasedShape, colors: List<Color>, ink: Color): Modifier {
    val behind = rememberGlassPalette()
    val brush = remember(colors, ink, behind) { Brush.linearGradient(colors.map { solveGlassTint(it, ink, behind, 0.62f) }) }
    return liquidGlass(shape, colors.first(), tintBrush = { brush }, floating = true)
}
