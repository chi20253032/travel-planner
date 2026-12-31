package com.example.core.uikit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.core.designsystem.contrastRatio
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlin.math.hypot
import kotlin.math.pow

// What a finger does to the surface of a liquid: it rises where it is touched, rings run out from there, and a
// drop of another color spreads through it.

/** Rings that run out from a point, and a rise under the finger. Both bend [content]; the edge stays where it is. */
private const val WAVE = """
uniform shader content;
uniform float4 area;
uniform float2 at;
uniform float front;
uniform float width;
uniform float amount;
uniform float rise;
uniform float riseReach;
uniform float split;

half4 main(float2 p) {
    float2 v = p - at;
    float l = max(length(v), 0.001);
    float2 n = v / l;
    float x = (l - front) / width;
    float ring = sin(x * 2.6) * exp(-x * x * 0.7);
    float up = l * rise * exp(-(l * l) / (riseReach * riseReach));
    float2 toEdge = min(p - area.xy, area.zw - p);
    float free = smoothstep(0.0, 14.0, min(toEdge.x, toEdge.y) + 4.0);
    // Never past the point itself, so that nothing is seen twice and words stay words.
    float shift = clamp(ring * amount + up, -0.4 * l, 0.4 * l);
    half4 c = content.eval(p - n * shift * free);
    float side = max(-ring * n.y - ring * n.x, 0.0);
    float lit = side * side / (side + 0.22) * min(amount * 0.055, 0.24);
    half3 light = half3(half(lit));
    if (split > 0.0) {
        // Only what is seen through the glass parts into its colors, and so does the light on the ring.
        float apart = shift * free * 0.30 * split;
        c.r = content.eval(p - n * (shift * free + apart)).r;
        c.b = content.eval(p - n * (shift * free - apart)).b;
        float3 rainbow = 0.5 + 0.5 * cos(6.2831853 * (x * 0.30 + float3(0.0, 0.33, 0.67)));
        light = half3(lit * mix(float3(1.0), rainbow * 1.7, 0.55 * split));
    }
    return c + half4(light * c.a, 0.0);
}"""

/** Words that change their color where the new color of the glass has reached them, and not before. */
private const val INK = """
uniform shader content;
uniform float2 at;
uniform float edge;
uniform float soft;
uniform float4 now;
uniform float4 was;

half4 main(float2 p) {
    half4 c = content.eval(p);
    if (c.a < 0.003) return c;
    float3 rgb = float3(c.rgb) / float(c.a);
    // Only what is written in the ink: pictures and colored signs keep their colors.
    float written = 1.0 - smoothstep(0.10, 0.34, distance(rgb, now.rgb));
    float before = smoothstep(edge - soft, edge, length(p - at));
    return half4(half3(mix(rgb, was.rgb, written * before)) * c.a, c.a);
}"""

internal val WAVE_SHADERS = listOf(WAVE, INK, MELT, CAUSTIC, GLINT, VESSEL, RIPPLES, STREAM, OVERFLOW, RAIN_SHADER)

/** The surface of one piece of glass. */
internal class GlassWave {
    private val run = Animatable(1f, 0.001f)
    private var from = Offset.Zero
    private var power = 1f

    /** False while a ring is still on its way over most of the glass. */
    val ready: Boolean get() = run.value > 0.5f

    /** [strength] is 1 for a touch, and more for a finger that is quick. */
    suspend fun start(at: Offset, strength: Float = 1f) {
        from = at
        power = strength
        run.snapTo(0f)
        run.animateTo(1f, tween(820, easing = LinearOutSlowInEasing))
    }

    private fun Density.uniforms(size: Size, shift: Offset, finger: Offset, press: Float, split: Float, set: (String, FloatArray) -> Unit) {
        val t = run.value
        val going = t < 1f
        val at = if (going) from else finger
        val far = maxOf(hypot(at.x, at.y), hypot(size.width - at.x, at.y), hypot(at.x, size.height - at.y), hypot(size.width - at.x, size.height - at.y))
        val width = 24.dp.toPx()
        // A small piece has shallow water.
        val deep = lerp(2.4.dp.toPx(), 5.5.dp.toPx(), ((size.height - 40.dp.toPx()) / 80.dp.toPx()).coerceIn(0f, 1f))
        set("area", floatArrayOf(shift.x, shift.y, shift.x + size.width, shift.y + size.height))
        set("at", floatArrayOf(at.x + shift.x, at.y + shift.y))
        set("front", floatArrayOf((far + width * 2f) * t))
        set("width", floatArrayOf(width))
        set("amount", floatArrayOf(if (going) power * deep * (t * 7f).coerceAtMost(1f) * (1f - t).pow(1.2f) else 0f))
        set("rise", floatArrayOf(0.22f * press))
        set("riseReach", floatArrayOf(34.dp.toPx()))
        set("split", floatArrayOf(split))
    }

    private fun still(press: Float) = run.value >= 1f && press < 0.004f

    /** Bends what is seen through the glass. */
    fun bend(scope: BackdropEffectScope, finger: Offset, press: Float, shift: Offset = Offset.Zero) {
        if (still(press)) return
        scope.runtimeShaderEffect("Wave", WAVE, "content") {
            scope.uniforms(scope.size, Offset(scope.padding, scope.padding) + shift, finger, press, 1f) { name, v -> put(this, name, v) }
        }
    }

    private val shader = if (isRuntimeShaderSupported()) RuntimeShader(WAVE) else null

    /** Bends what is written on the glass, in step with that. */
    fun effect(density: Density, size: Size, finger: Offset, press: Float) = shader?.takeIf { !still(press) && size.minDimension > 0f }?.let {
        density.uniforms(size, Offset.Zero, finger, press, 0f) { name, v -> put(it, name, v) }
        shaderEffect(it, "content")
    }

    private fun put(shader: RuntimeShader, name: String, v: FloatArray) = when (v.size) {
        1 -> shader.setFloatUniform(name, v[0])
        2 -> shader.setFloatUniform(name, v[0], v[1])
        else -> shader.setFloatUniform(name, v[0], v[1], v[2], v[3])
    }
}

/** What floats on a surface that [wave] runs through. */
internal fun Modifier.rocking(wave: GlassWave): Modifier = drawWithCache {
    val layer = obtainGraphicsLayer()
    var ready = false
    onDrawWithContent {
        val effect = wave.effect(this, size, Offset.Zero, 0f)
        // Android shows a layer that has just got an effect only one frame later.
        if (effect == null || !ready) drawContent()
        if (effect != null) {
            layer.renderEffect = effect
            layer.record { this@onDrawWithContent.drawContent() }
            drawLayer(layer)
        }
        ready = effect != null
    }
}

/** A change of color runs through the glass from where it was touched, like ink through water. */
/** Color that glass is deeply dyed with, so that white words stand on it. */
private fun Color.isDeepDye(): Boolean = alpha >= DEEP - 0.01f && maxOf(red, green, blue) - minOf(red, green, blue) > 0.24f && luminance() < 0.32f

/**
 * Colored glass does not lie over what is behind it like a veil: it swallows every color but its own. A veil of red over
 * green turns brown; red glass before green stays red, only darker.
 */
private fun Color.swallowing(): Color = if (isDeepDye()) lerp(copy(alpha = 1f), Color.White, LEAKS) else Color.White

/** And what falls onto it from the front makes it glow in its own color. */
private fun Color.glowing(): Color = if (isDeepDye()) copy(alpha = if (alpha > 0.7f) GLOWS_AT_NIGHT else GLOWS) else this

/** [path] filled with [color], as dyed glass where it is a deep dye: a label that only shows something is of the same glass as a button. */
internal fun DrawScope.drawDyed(path: Path, color: Color) {
    if (color.isDeepDye()) drawPath(path, color.swallowing(), blendMode = BlendMode.Multiply)
    drawPath(path, color.glowing())
}

internal const val DEEP = 0.62f
private const val LEAKS = 0.14f
private const val GLOWS = 0.52f

/** Before a dark wallpaper little light comes through from behind, so the dye itself has to shine. */
internal const val DEEP_AT_NIGHT = 0.80f
private const val GLOWS_AT_NIGHT = 0.80f

/** True for a strong color that white words stand on, whatever it lies on. */
internal fun isDyed(color: Color, ink: Color): Boolean = color.alpha > 0.99f && ink.luminance() > 0.9f && color.isDeepDye()

/**
 * At night Material makes its strong colors pale, with dark words on them. As glass that is a milky veil; dyed glass is
 * as deep at night as by day, and the words on it are white. Null for what is no strong color or is deep already.
 */
fun nightDye(color: Color, ink: Color): Color? {
    val high = maxOf(color.red, color.green, color.blue)
    val low = minOf(color.red, color.green, color.blue)
    if (color.alpha < 0.99f || high - low < 0.13f || color.luminance() < 0.28f || ink.luminance() > 0.25f) return null
    // The same hue, but pure and a shade darker.
    val pure = ((high - low) / high * 2.9f).coerceIn(0.70f, 0.90f)
    fun part(c: Float) = 0.86f * (1f - pure * (high - c) / (high - low))
    var dye = Color(part(color.red), part(color.green), part(color.blue))
    // Yellow and green are bright even when they are pure.
    while (dye.luminance() > 0.28f) dye = lerp(dye, Color.Black, 0.06f)
    return dye
}

/** What deeply dyed glass of [color] looks like in front of [behind], with the light on it where the words stand. */
fun dyedGlass(color: Color, behind: Color): Color {
    val through = lerp(color.copy(alpha = 1f), Color.White, LEAKS).let { Color(it.red * behind.red, it.green * behind.green, it.blue * behind.blue) }
    return Color.White.copy(alpha = 0.05f).compositeOver(color.glowing().compositeOver(through))
}

/** [color] as deep dye that [ink], which is light, can be read on in front of all of [behind]; null when that is not what it is. */
fun solveDye(color: Color, ink: Color, behind: List<Color>, contrast: Float, night: Boolean = false): Color? {
    if (ink.luminance() < 0.6f || !color.copy(alpha = DEEP).isDeepDye()) return null
    // As bright as the words allow: a dark red would look like wood.
    val high = maxOf(color.red, color.green, color.blue)
    val more = (0.80f / high).coerceAtLeast(1f)
    val bright = Color(color.red * more, color.green * more, color.blue * more)
    for (step in 0..24) {
        val dye = lerp(bright, Color.Black, step / 32f).copy(alpha = if (night) DEEP_AT_NIGHT else DEEP)
        if (behind.all { contrastRatio(ink, dyedGlass(dye, it)) >= contrast }) return dye
    }
    return null
}

internal class GlassDye {
    private val spread = Animatable(1f, 0.001f)
    private var color: Color? = null
    private var before: Color? = null
    private var waiting = false

    /** Reads [spread] also while waiting: otherwise nothing draws this anew once it starts. */
    private fun progress(): Float = spread.value.let { if (waiting) 0f else it }
    private var shown = Color.Transparent
    private var ink = Color.Unspecified
    private var inkBefore = Color.Unspecified
    private val shader = if (isRuntimeShaderSupported()) RuntimeShader(INK) else null

    fun changedTo(to: Color, words: Color) {
        if (color != null && color != to) {
            before = shown
            inkBefore = ink
            waiting = true
        }
        color = to
        ink = words
    }

    private fun Density.edge(size: Size, at: Offset, t: Float): Float {
        val far = maxOf(hypot(at.x, at.y), hypot(size.width - at.x, at.y), hypot(at.x, size.height - at.y), hypot(size.width - at.x, size.height - at.y))
        return ((far + SOFT.toPx() * 2f) * t).coerceAtLeast(1f)
    }

    /** What is written on the glass changes its color together with the glass below it. */
    fun words(touch: GlassTouch?): Modifier = if (shader == null) Modifier else Modifier.drawWithCache {
        val layer = obtainGraphicsLayer()
        var ready = false
        onDrawWithContent {
            val t = progress()
            val changing = before != null && t < 1f && inkBefore != ink && inkBefore != Color.Unspecified
            // Android shows a layer that has just got an effect only one frame later, so it is made ready by the press.
            val wanted = changing || (touch?.pressed ?: 0f) > 0.004f
            if (wanted) {
                val at = touch?.touched ?: center
                val old = if (changing) inkBefore else ink
                shader.setFloatUniform("at", at.x, at.y)
                shader.setFloatUniform("edge", if (changing) edge(size, at, t) else 1f)
                shader.setFloatUniform("soft", SOFT.toPx())
                shader.setFloatUniform("now", ink.red, ink.green, ink.blue, 1f)
                shader.setFloatUniform("was", old.red, old.green, old.blue, 1f)
                layer.renderEffect = shaderEffect(shader, "content")
                layer.record { this@onDrawWithContent.drawContent() }
            }
            if (!wanted || !ready) drawContent()
            if (wanted) drawLayer(layer)
            ready = wanted
        }
    }

    suspend fun run() {
        if (!waiting) return
        spread.snapTo(0f)
        waiting = false
        spread.animateTo(1f, spring(1f, 240f, 0.001f))
        before = null
    }

    fun draw(scope: DrawScope, now: Color, from: Offset?): Unit = with(scope) {
        val old = before
        val t = progress()
        if (old == null || t >= 1f) {
            shown = now
            if (now.isDeepDye()) {
                drawRect(now.swallowing(), blendMode = BlendMode.Multiply)
                drawRect(now.glowing())
                drawRect(sheen(size.height))
            } else drawRect(now)
            return@with
        }
        val at = from ?: center
        val soft = SOFT.toPx()
        val edge = edge(size, at, t)
        fun spreading(to: Color, was: Color) = Brush.radialGradient(*blending(to, was, (edge - soft) / edge), center = at, radius = edge)
        if (now.isDeepDye() || old.isDeepDye()) {
            drawRect(spreading(now.swallowing(), old.swallowing()), blendMode = BlendMode.Multiply)
            drawRect(sheen(size.height), alpha = if (now.isDeepDye()) (if (old.isDeepDye()) 1f else t) else 1f - t)
        }
        drawRect(spreading(now.glowing(), old.glowing()))
    }

    private var sheenOf = -1f
    private var sheen: Brush = SolidColor(Color.Transparent)

    /** The upper side lies in the light, and what has gone through the glass gathers at the lower one. */
    private fun sheen(height: Float): Brush {
        if (sheenOf != height) {
            sheenOf = height
            sheen = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.16f), 0.18f to Color.White.copy(alpha = 0.10f), 0.40f to Color.White.copy(alpha = 0.03f), 0.58f to Color.White.copy(alpha = 0f),
                0.76f to Color.White.copy(alpha = 0.02f), 1f to Color.White.copy(alpha = 0.12f), startY = 0f, endY = height
            )
        }
        return sheen
    }

    private companion object {
        val SOFT = 34.dp
    }
}

@Composable
internal fun rememberDye(color: Color, ink: Color): GlassDye {
    val dye = remember { GlassDye() }
    dye.changedTo(color, ink)
    LaunchedEffect(color) { dye.run() }
    return dye
}
