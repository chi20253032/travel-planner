package com.example.core.uikit

import com.example.core.designsystem.LocalLiquidGlassTokens
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.Transition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.isRuntimeShaderSupported
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sign
import kotlin.math.tanh
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Glass as a liquid: pieces of it run together and tear apart, a screen opens as a drop that spreads,
// and what is scrolled gives way and swings back.

/** Two round boxes whose surfaces run together with a neck; light bends at the rim of what they form. */
private const val GOO = """
uniform shader content;
uniform float4 a;
uniform float ra;
uniform float4 b;
uniform float rb;
uniform float neck;
uniform float reach;
uniform float amount;
uniform float2 light;
uniform float shine;
uniform float line;
uniform float shade;
uniform float shadeReach;
uniform float solid;
uniform float ruffle;
uniform float phase;
uniform float gentle;
uniform float4 tint;
uniform float4 other;

float box(float2 p, float4 r, float c) {
    float2 h = (r.zw - r.xy) * 0.5;
    float2 q = abs(p - (r.xy + r.zw) * 0.5) - h + float2(c);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - c;
}

float field(float2 p) {
    // Waves run along the edge while the glass is in a hurry.
    float2 w = p + ruffle * float2(sin(p.y * 0.030 + phase), sin(p.x * 0.024 - phase * 1.3));
    float x = box(w, a, ra);
    if (b.z <= b.x) return x;
    float y = box(p, b, rb);
    float k = max(neck, 0.001);
    float h = max(k - abs(x - y), 0.0) / k;
    return min(x, y) - h * h * h * k / 6.0;
}

half4 main(float2 p) {
    float d = field(p);
    float below = field(p - float2(0.0, shadeReach * 0.18));
    float s = clamp(1.0 - below / shadeReach, 0.0, 1.0);
    float dusk = shade * s * s * solid;
    if (d > 0.5) return half4(0.0, 0.0, 0.0, half(dusk));
    float4 hue = tint;
    // Where two colors meet they run into each other.
    if (b.z > b.x) hue = mix(tint, other, clamp(0.5 + (box(p, a, ra) - box(p, b, rb)) / max(neck, 1.0), 0.0, 1.0));
    if (d < -max(reach, line)) {
        // Behind the flat middle nothing is bent, so there is no need to work out which way.
        half3 plain = mix(content.eval(p).rgb, half3(hue.rgb), half(hue.a));
        return half4(min(plain, half3(1.0)) * half(solid), half(solid + dusk * (1.0 - solid)));
    }
    float2 g = float2(field(p + float2(1.0, 0.0)) - field(p - float2(1.0, 0.0)), field(p + float2(0.0, 1.0)) - field(p - float2(0.0, 1.0)));
    float2 n = g / max(length(g), 0.001);
    float t = clamp(1.0 + d / reach, 0.0, 1.0);
    // A steep rim shows what lies behind it twice, the second time mirrored. Over words the rim is flatter: they
    // are only drawn out, and stay in one piece.
    float bend = mix(1.0 - sqrt(max(1.0 - t * t, 0.0)), t * t, gentle) * amount;
    half4 mid = content.eval(p - n * bend);
    half red = content.eval(p - n * bend * 1.10).r;
    half blue = content.eval(p - n * bend * 0.90).b;
    half3 c = half3(red, mid.g, blue);
    c = mix(c, half3(hue.rgb), half(hue.a));
    float edge = clamp(1.0 + d / line, 0.0, 1.0) * pow(abs(dot(n, light)), 1.6);
    // Where light is bent most it parts into its colors.
    float3 rainbow = 0.5 + 0.5 * cos(6.2831853 * (dot(n, float2(-light.y, light.x)) * 0.55 + t * 0.4 + float3(0.0, 0.33, 0.67)));
    c += half3(edge * shine * mix(float3(1.0), rainbow * 1.35, 0.30));
    c += half3((rainbow - 0.5) * t * t * t * 0.10 * shine);
    float cover = clamp(0.5 - d, 0.0, 1.0) * solid;
    return half4(clamp(c, half3(0.0), half3(1.0)) * half(cover), half(cover + dusk * (1.0 - cover)));
}"""

/** Draws [GOO]. Lengths are in pixels, [light] is in degrees. */
internal fun BackdropEffectScope.goo(
    a: Rect, ra: Float, b: Rect, rb: Float, neck: Float, reach: Float, amount: Float, light: Float,
    shine: Float, line: Float, shade: Float, shadeReach: Float, ruffle: Float = 0f, phase: Float = 0f, solid: Float = 1f,
    gentle: Float = 0f, tint: Color, other: Color = tint
) = runtimeShaderEffect("Goo", GOO, "content") {
    val away = light * 0.017453292f
    setFloatUniform("a", a.left, a.top, a.right, a.bottom)
    setFloatUniform("ra", ra)
    setFloatUniform("b", b.left, b.top, b.right, b.bottom)
    setFloatUniform("rb", rb)
    setFloatUniform("neck", neck)
    setFloatUniform("reach", reach)
    setFloatUniform("amount", amount)
    setFloatUniform("light", cos(away), sin(away))
    setFloatUniform("shine", shine)
    setFloatUniform("line", line)
    setFloatUniform("shade", shade)
    setFloatUniform("shadeReach", shadeReach)
    setFloatUniform("ruffle", ruffle)
    setFloatUniform("phase", phase)
    setFloatUniform("solid", solid)
    setFloatUniform("gentle", gentle)
    // As plain numbers: Android and the desktop disagree on whether a color comes multiplied by its alpha.
    setFloatUniform("tint", tint.red, tint.green, tint.blue, tint.alpha)
    setFloatUniform("other", other.red, other.green, other.blue, other.alpha)
}

/**
 * The glass of an overlay together with the thing it comes from: while it opens it hangs on that by a neck,
 * which grows thin and tears. It lies in the same layout as what it is held around.
 */
@Composable
internal fun GooGlass(morph: GlassMorph, behind: Backdrop, exportTo: LayerBackdrop?, dark: Boolean) {
    val area = morph.area() ?: return
    val light = LocalGlassLight.current
    Box(
        Modifier
            .layout { measurable, _ ->
                val glass = measurable.measure(Constraints.fixed(area.width.roundToInt().coerceAtLeast(1), area.height.roundToInt().coerceAtLeast(1)))
                layout(0, 0) { glass.place(area.left.roundToInt(), area.top.roundToInt()) }
            }
            .drawBackdrop(
                backdrop = behind,
                shape = { RectangleShape },
                effects = {
                    val now = morph.glassNow() ?: return@drawBackdrop
                    val t = morph.progress()
                    val g = t.coerceIn(0f, 1f)
                    vibrancy()
                    blur(GlassMorph.BLUR.toPx() * g)
                    // Blurring has made the picture larger on every side.
                    val shift = Offset(padding - area.left.roundToInt(), padding - area.top.roundToInt())
                    val glass = now.translate(shift)
                    val drop = morph.dropNow()?.translate(shift)
                    val corner = morph.cornerNow(now, this)
                    goo(
                        a = glass, ra = corner,
                        b = drop ?: Rect.Zero, rb = drop?.let { minOf(it.minDimension / 2f, 28.dp.toPx()) } ?: 0f,
                        neck = 110.dp.toPx() * (1f - g) * (g * 5f).coerceAtMost(1f),
                        reach = minOf(24.dp.toPx(), glass.minDimension / 3f).coerceAtLeast(1f),
                        amount = minOf(52.dp.toPx(), glass.minDimension / 2f),
                        light = light(), shine = if (dark) 0.60f else 0.95f, line = 2.2.dp.toPx(),
                        shade = if (dark) 0.40f else 0.20f, shadeReach = 26.dp.toPx(),
                        ruffle = 5.dp.toPx() * tanh(morph.haste() / 4f), phase = t * 7f,
                        solid = (t * if (morph.replaces) 40f else 7f).coerceIn(0f, 1f), tint = morph.tint
                    )
                },
                highlight = null,
                shadow = null,
                exportedBackdrop = exportTo
            )
    )
}

/**
 * The lens over what is chosen in a row. On its way it is a drop: the front runs ahead, the rear lets go late and
 * grows small, and a neck holds the two together until they are one again.
 * It is drawn inside a [window] of constant size, because Android leaves a layer empty for a frame whenever it grows.
 */
@Composable
internal fun LiquidLens(
    drag: GlassDrag,
    behind: Backdrop,
    window: () -> Rect?,
    place: (Float) -> Rect?,
    swell: DpOffset,
    rest: Color = Color.Transparent,
    restsClear: Boolean = true,
    /** Zero where the lens has become one with the glass that it lies on. */
    strength: () -> Float = { 1f }
) {
    val dark = LocalLiquidGlassTokens.current.isDark
    val light = LocalGlassLight.current
    val room = 24.dp
    Box(
        Modifier
            .gliding { window()?.inflate(room.toPx()) }
            .drawBackdrop(
                backdrop = behind,
                shape = { RectangleShape },
                effects = {
                    val from = window()?.inflate(room.toPx())
                    val shift = from?.let { Offset(padding - it.left.roundToInt(), padding - it.top.roundToInt()) } ?: Offset.Zero
                    val p = drag.press
                    val pull = abs(drag.velocity) / 8f
                    val front = place(drag.value)?.let {
                        val up = (drag.scaleX - 1f) / 0.2f * if (restsClear) 1f else 0.5f
                        it.scaled(
                            (1f + swell.x.toPx() * up / it.width.coerceAtLeast(1f)) * (1f + pull.coerceAtMost(0.12f)),
                            (1f + swell.y.toPx() * up / it.height.coerceAtLeast(1f)) * (1f - (pull * 0.4f).coerceAtMost(0.10f))
                        ).translate(shift)
                    } ?: Rect.Zero
                    val apart = abs(drag.value - drag.tail)
                    val small = 1f - 0.45f * apart.coerceAtMost(1f)
                    val rear = if (apart < 0.02f) Rect.Zero else place(drag.tail)?.scaled(small, small)?.translate(shift) ?: Rect.Zero
                    goo(
                        a = front, ra = front.minDimension / 2f,
                        b = rear, rb = rear.minDimension / 2f,
                        // Drawn out over more than a tab, the neck gets thinner and tears.
                        neck = 72.dp.toPx() * apart.coerceAtMost(1f) * (1f - ((apart - 1.1f) / 0.9f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }),
                        gentle = 1f, reach = 28.dp.toPx(), amount = 7.5.dp.toPx() * p, light = light(),
                        shine = (if (dark) 0.60f else 0.95f) * (if (restsClear) 1f else p) * strength(), line = 1.6.dp.toPx(),
                        shade = (if (dark) 0.34f else 0.20f) * (if (restsClear) 0.4f + 0.6f * p else p) * strength(), shadeReach = 14.dp.toPx(),
                        ruffle = 1.1.dp.toPx() * tanh(drag.velocity / 3f), phase = drag.value * 3f,
                        tint = lerp(rest, Color.White.copy(alpha = 0.10f), p).let { it.copy(alpha = it.alpha * strength()) }
                    )
                },
                highlight = null,
                shadow = null
            )
    )
}

private fun Rect.scaled(x: Float, y: Float) =
    Rect(center.x - width * x / 2f, center.y - height * y / 2f, center.x + width * x / 2f, center.y + height * y / 2f)

/** One side of a circle that spreads from a point: what is inside it, bent along its rim, or what it leaves. */
private const val REVEAL = """
uniform shader content;
uniform float2 at;
uniform float radius;
uniform float reach;
uniform float amount;
uniform float inner;
uniform float4 card;
uniform float corner;
uniform float solid;

/** Which way the front faces at a point, and how far that lies outside of it. */
float3 front(float2 p) {
    if (card.z > 0.0) {
        // A card that widens: its edges swing a little on their way.
        float2 v = p - card.xy;
        float2 q = abs(v) - card.zw + float2(corner);
        float2 o = max(q, float2(0.0));
        float l = length(o);
        float2 n = l > 0.001 ? o / l : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
        float wave = 5.0 * sin(p.y * 0.011 + card.w * 0.012) + 4.0 * sin(p.x * 0.013 - card.z * 0.014);
        return float3(n * float2(v.x < 0.0 ? -1.0 : 1.0, v.y < 0.0 ? -1.0 : 1.0), l + min(max(q.x, q.y), 0.0) - corner + wave * solid);
    }
    float2 v = p - at;
    float l = length(v);
    // The front of a spreading drop is never quite round.
    float angle = atan(v.y, v.x);
    return float3(v / max(l, 0.001), l - radius * (1.0 + 0.022 * sin(angle * 3.0 + radius * 0.004) + 0.014 * sin(angle * 5.0 - radius * 0.006)));
}

half4 main(float2 p) {
    float3 f = front(p);
    float2 n = f.xy;
    float d = f.z;
    if (inner < 0.5) {
        float keep = max(clamp(0.5 + d, 0.0, 1.0), 1.0 - solid);
        // The drop pushes a swell in front of it.
        float x = max(d, 0.0) / reach;
        float swell = sin(x * 4.2) * exp(-x * 1.1) * amount * 0.10;
        // And its light runs ahead of it.
        float ahead = exp(-max(d, 0.0) / (reach * 0.55)) * 0.20 * clamp(radius / (reach * 2.0), 0.0, 1.0);
        half4 old = content.eval(p - n * swell);
        return min(old + half4(half(ahead)) * (1.0 - old.a * 0.55), half4(1.0)) * half(keep);
    }
    if (d > 0.5) return half4(0.0);
    // Behind the flat middle nothing is bent.
    if (d < -max(reach * 2.4, 5.0)) return min(content.eval(p), half4(1.0)) * half(solid);
    // Near the front the bend grows so fast that one look per dot tears letters into teeth. Seven looks across the
    // dot, each with its own share of the spectrum, give a soft picture and an even rainbow instead.
    half4 sum = half4(0.0);
    half3 parted = half3(0.0);
    half full = 1.0;
    for (int i = 0; i < 7; i++) {
        float s = (float(i) - 3.0) / 3.0;
        float t = clamp(1.0 + (d + s * 0.5) / reach, 0.0, 0.992);
        float bend = (1.0 - sqrt(1.0 - t * t)) * amount;
        half4 seen = content.eval(p - n * (bend + min(bend * 0.12, reach * 0.035) * s));
        sum += seen;
        parted += seen.rgb * half3(half(max(s, 0.0)), half(1.0 - abs(s)), half(max(-s, 0.0)));
        full = min(full, seen.a);
    }
    half4 mid = sum / 7.0;
    parted *= half3(0.5, 0.33333, 0.5);
    // Colors part only within what is there: between words and empty glass there is nothing to split.
    half4 c = half4(mix(mid.rgb, parted, full * full * full * 0.6 * half(1.0 - smoothstep(0.30, 0.75, 1.0 + d / reach))), mid.a);
    float rim = clamp(1.0 + d / 5.0, 0.0, 1.0);
    float lit = rim * (0.25 + 0.55 * pow(abs(dot(n, float2(0.7071, 0.7071))), 1.6));
    // Behind the front the light thins out slowly, and parts into its colors on the way.
    float back = clamp(1.0 + d / (reach * 2.4), 0.0, 1.0);
    float3 rainbow = 0.5 + 0.5 * cos(6.2831853 * (back * 1.15 + float3(0.0, 0.33, 0.67)));
    float3 glow = back * back * back * 0.20 * mix(float3(1.0), rainbow * 1.6, 0.35);
    half3 light = half3(float3(lit) + glow) * (1.0 - c.a * 0.4);
    c = c + half4(light, max(light.r, max(light.g, light.b)));
    return min(c, half4(1.0)) * half(clamp(0.5 - d, 0.0, 1.0) * solid);
}"""

/** How one screen gives way to another, where that is known: out of a card on [from], or back into it. */
internal class CardWay(val card: Rect, val inner: Boolean)

/** Screens of glass change like a drop that lands where the finger was and spreads over the old one, or as the card that was pressed. */
@Composable
internal fun spreading(transition: Transition<EnterExitState>, way: () -> CardWay? = { null }): Modifier {
    if (!isPureGlass() || !isRuntimeShaderSupported()) return Modifier
    val host = LocalOverlayHost.current
    val shown by transition.animateFloat(
        transitionSpec = { spring(0.92f, 105f, 0.0008f) }, label = "glass_spread"
    ) { if (it == EnterExitState.Visible) 1f else 0f }
    // What came in as a drop runs together again if it is called back; what was there is covered.
    val role = remember { SpreadRole(transition.currentState == EnterExitState.PreEnter) }
    if (transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible) {
        role.inner = false
        role.at = null
    }
    val shader = remember { RuntimeShader(REVEAL) }
    var place by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    return Modifier.positioned { place = it }.graphicsLayer {
        val moving = transition.currentState != transition.targetState
        if (!moving || size.minDimension < 1f) {
            renderEffect = null
            return@graphicsLayer
        }
        val here = place?.takeIf { it.isAttached }
        val stage = host?.origin?.takeIf { it.isAttached }
        if (role.at == null) role.at = host?.recentTouch()?.let { if (here != null && stage != null) here.localPositionOf(stage, it) else it }
            ?: Offset(size.width / 2f, size.height)
        val at = role.at!!
        val far = maxOf(hypot(at.x, at.y), hypot(size.width - at.x, at.y), hypot(at.x, size.height - at.y), hypot(size.width - at.x, size.height - at.y))
        val along = way()
        val inner = along?.inner ?: role.inner
        val open = (if (inner) shown else 1f - shown).coerceAtLeast(0f)
        if (along != null) {
            val corner = if (here != null && stage != null) here.localPositionOf(stage, Offset.Zero) else Offset.Zero
            val from = along.card.translate(corner)
            val room = 60.dp.toPx()
            // It is wide first, and high a little later.
            val high = open * (0.70f + 0.30f * open.coerceAtMost(1f))
            val left = from.left + (-room - from.left) * open
            val right = from.right + (size.width + room - from.right) * open
            val top = from.top + (-room - from.top) * high
            val bottom = from.bottom + (size.height + room - from.bottom) * high
            shader.setFloatUniform("card", (left + right) / 2f, (top + bottom) / 2f, (right - left).coerceAtLeast(2f) / 2f, (bottom - top).coerceAtLeast(2f) / 2f)
            shader.setFloatUniform("corner", minOf((28.dp.toPx() + 14.dp.toPx() * open), (right - left).coerceAtLeast(2f) / 2f, (bottom - top).coerceAtLeast(2f) / 2f))
        } else {
            shader.setFloatUniform("card", 0f, 0f, 0f, 0f)
            shader.setFloatUniform("corner", 0f)
        }
        // At its very start and end the card itself is seen, and no small piece of the screen in its place.
        shader.setFloatUniform("solid", if (along == null) 1f else (open * 5f).coerceIn(0f, 1f))
        shader.setFloatUniform("at", at.x, at.y)
        shader.setFloatUniform("radius", far * 1.06f * open)
        shader.setFloatUniform("reach", 46.dp.toPx())
        shader.setFloatUniform("amount", 74.dp.toPx())
        shader.setFloatUniform("inner", if (inner) 1f else 0f)
        renderEffect = shaderEffect(shader, "content")
        clip = true
        compositingStrategy = CompositingStrategy.Offscreen
    }
}

private class SpreadRole(var inner: Boolean) {
    var at: Offset? = null
}

/** How strongly what is on the screen is being scrolled, from -1 to 1. Read only while drawing. */
internal val LocalScrollPull = staticCompositionLocalOf<() -> Float> { { 0f } }

/** The same as water feels it: it comes later, goes further, and swings a few times before it lies still. */
internal val LocalScrollSway = staticCompositionLocalOf<() -> Float> { { 0f } }

/** False where the phone is set to show no animations: then nothing may sway or flow, either. */
internal fun CoroutineScope.moves(): Boolean = coroutineContext[MotionDurationScale]?.scaleFactor != 0f

/** Watches everything that scrolls inside and turns its speed into a pull that swings back. */
internal class ScrollPull(private val scope: CoroutineScope) : NestedScrollConnection {
    private val pull = Animatable(0f, 0.002f)
    val value: () -> Float = { pull.value }
    private val water = Animatable(0f, 0.004f)
    val sway: () -> Float = { water.value }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (abs(consumed.y) > 0.5f && scope.moves()) scope.launch {
            // A frame's way: 40 pixels are a brisk scroll already.
            pull.animateTo(tanh(consumed.y / 90f), spring(1f, 260f, 0.002f), pull.velocity)
            pull.animateTo(0f, spring(0.42f, 190f, 0.002f), pull.velocity)
        }
        if (abs(consumed.y) > 0.5f && scope.moves()) scope.launch {
            water.animateTo(tanh(consumed.y / 70f), spring(1f, 62f, 0.004f), water.velocity)
            water.animateTo(0f, spring(0.26f, 58f, 0.004f), water.velocity)
        }
        return Offset.Zero
    }
}

@Composable
internal fun rememberScrollPull(): ScrollPull {
    val scope = rememberCoroutineScope()
    return remember(scope) { ScrollPull(scope) }
}

internal fun Modifier.pulledBy(pull: ScrollPull): Modifier = nestedScroll(pull)

/** Ends of lists give way like rubber and swing back, faster the harder they are hit. */
internal data class LiquidOverscroll(private val scope: CoroutineScope, private val drop: PullDrop? = null) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = Effect(scope, drop)

    private class Effect(private val scope: CoroutineScope, private val drop: PullDrop?) : OverscrollEffect {
        private val over = Animatable(Offset.Zero, Offset.VectorConverter, Offset(0.5f, 0.5f))
        private var pulled = Offset.Zero

        override val isInProgress: Boolean get() = over.value != Offset.Zero

        override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
            if (source != NestedScrollSource.UserInput) return performScroll(delta)
            if (!over.isRunning) pulled = over.value else pulled = over.value.also { scope.launch { over.stop() } }
            // First what is stretched goes back, then the list moves.
            val back = Offset(relax(pulled.x, delta.x), relax(pulled.y, delta.y))
            val rest = delta - back
            val used = performScroll(rest)
            val left = rest - used
            val next = pulled + back + Offset(rubber(pulled.x, left.x), rubber(pulled.y, left.y))
            if (next != pulled || over.value != next) {
                if (next.y != pulled.y) drop?.pulled(next.y)
                pulled = next
                scope.launch { over.snapTo(next) }
            }
            return delta
        }

        override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
            drop?.released()
            val left = velocity - performFling(velocity)
            over.animateTo(Offset.Zero, spring(0.62f, 210f, Offset(0.5f, 0.5f)), Offset(left.x, left.y) * 0.35f + over.velocity * 0.2f)
        }

        override val node: DelegatableNode = object : Modifier.Node(), LayoutModifierNode {
            override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
                val content = measurable.measure(constraints)
                return layout(content.width, content.height) {
                    content.placeWithLayer(IntOffset.Zero) {
                        val by = over.value
                        translationX = by.x
                        translationY = by.y
                    }
                }
            }
        }

        private fun relax(from: Float, by: Float): Float =
            if (from == 0f || sign(from) == sign(by)) 0f else if (abs(by) > abs(from)) -from else by

        private fun rubber(from: Float, by: Float): Float = by * 0.55f * exp(-abs(from) / 260f)
    }
}

/** A round lens over the finger that enlarges the words under it while plain text is held. */
@Composable
internal fun Loupe(behind: Backdrop, at: () -> Offset?, dark: Boolean) {
    var last by remember { mutableStateOf(Offset.Zero) }
    val open = remember { Animatable(0f, 0.002f) }
    val shown = at() != null
    at()?.let { last = it }
    LaunchedEffect(shown) { open.animateTo(if (shown) 1f else 0f, if (shown) spring(0.52f, 320f, 0.002f) else spring(1f, 700f, 0.002f)) }
    if (!shown && open.value <= 0.002f) return
    val wide = with(LocalDensity.current) { 124.dp.roundToPx() }
    val lift = with(LocalDensity.current) { 92.dp.roundToPx() }
    val middle = { IntOffset(last.x.roundToInt(), last.y.roundToInt() - lift) }
    Box(
        Modifier
            .offset {
                val t = open.value.coerceIn(0f, 1f)
                middle().let { IntOffset(it.x - wide / 2, it.y + (lift * (1f - t)).roundToInt() - wide / 2) }
            }
            .size(124.dp)
            .drawBackdrop(
                backdrop = behind,
                shape = { CircleShape },
                effects = {
                    lens(26.dp.toPx() * open.value.coerceIn(0f, 1f), 44.dp.toPx() * open.value.coerceIn(0f, 1f), chromaticAberration = true)
                },
                highlight = { edgeHighlight(dark) },
                shadow = { Shadow(radius = 18.dp, color = Color.Black.copy(alpha = 0.26f)) },
                innerShadow = { InnerShadow(radius = 8.dp, alpha = 0.5f) },
                layerBlock = {
                    val s = open.value.coerceAtLeast(0.05f)
                    scaleX = s
                    scaleY = s
                },
                onDrawBackdrop = { draw ->
                    val t = open.value.coerceIn(0f, 1f)
                    // The words under the finger come up into the middle of the lens.
                    drawContext.canvas.save()
                    drawContext.transform.scale(1f + 0.5f * t, 1f + 0.5f * t, Offset(size.width / 2f, size.height / 2f))
                    drawContext.transform.translate(0f, -lift.toFloat() * t)
                    draw()
                    drawContext.canvas.restore()
                }
            )
    )
}

/** Shows the loupe while something is held that has no use for a long press itself. */
internal fun Modifier.loupeOnHold(enabled: Boolean, show: (Offset?) -> Unit): Modifier = if (!enabled) this else pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
        if (down.isConsumed) return@awaitEachGesture
        var way = Offset.Zero
        try {
            withTimeout(viewConfiguration.longPressTimeoutMillis + 80L) {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: break
                    way += change.positionChange()
                    if (!change.pressed || change.isConsumed || way.getDistance() > viewConfiguration.touchSlop) break
                }
            }
            return@awaitEachGesture
        } catch (_: PointerEventTimeoutCancellationException) {
        }
        if (Carrying.now) return@awaitEachGesture
        try {
            show(down.position + way)
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                change.consume()
                if (!change.pressed) break
                show(change.position)
            }
        } finally {
            show(null)
        }
    }
}

/** Compiles the shaders of glass that opens and spreads, so that the first time is as smooth as every other. */
internal fun prepareGlass() {
    if (isRuntimeShaderSupported()) (listOf(GOO, REVEAL, BURST) + WAVE_SHADERS).forEach { runCatching { RuntimeShader(it) } }
}

/** [AnimatedVisibility] in the motion of the style: glass wells up out of its upper edge and is drawn in again. */
@Composable
fun ColumnScope.StyledVisibility(visible: Boolean, modifier: Modifier = Modifier, content: @Composable AnimatedVisibilityScope.() -> Unit) {
    if (isPureGlass()) AnimatedVisibility(visible, modifier, enter = wellIn(), exit = wellOut()) { Box(focusing(), propagateMinConstraints = true) { content() } }
    else AnimatedVisibility(visible, modifier, content = content)
}

internal fun wellIn(): EnterTransition = expandVertically(spring(0.62f, 260f, IntSize(1, 1)), Alignment.Top, clip = false) +
    scaleIn(spring(0.55f, 260f), 0.72f, TransformOrigin(0.5f, 0f)) + fadeIn(spring(1f, 420f))

internal fun wellOut(): ExitTransition = shrinkVertically(spring(1f, 340f, IntSize(1, 1)), Alignment.Top, clip = false) +
    scaleOut(spring(1f, 340f), 0.72f, TransformOrigin(0.5f, 0f)) + fadeOut(spring(1f, 620f))
