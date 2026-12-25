package com.example.core.uikit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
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
    float lit = max(-ring * n.y - ring * n.x, 0.0) * min(amount * 0.05, 0.20);
    return c + half4(half3(half(lit) * c.a), 0.0);
}"""

/** The surface of one piece of glass. */
internal class GlassWave {
    private val run = Animatable(1f, 0.001f)
    private var from = Offset.Zero

    suspend fun start(at: Offset) {
        from = at
        run.snapTo(0f)
        run.animateTo(1f, tween(820, easing = LinearOutSlowInEasing))
    }

    private fun Density.uniforms(size: Size, shift: Offset, finger: Offset, press: Float, set: (String, FloatArray) -> Unit) {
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
        set("amount", floatArrayOf(if (going) deep * (t * 7f).coerceAtMost(1f) * (1f - t).pow(1.2f) else 0f))
        set("rise", floatArrayOf(0.22f * press))
        set("riseReach", floatArrayOf(34.dp.toPx()))
    }

    private fun still(press: Float) = run.value >= 1f && press < 0.004f

    /** Bends what is seen through the glass. */
    fun bend(scope: BackdropEffectScope, finger: Offset, press: Float) {
        if (still(press)) return
        scope.runtimeShaderEffect("Wave", WAVE, "content") {
            scope.uniforms(scope.size, Offset(scope.padding, scope.padding), finger, press) { name, v -> put(this, name, v) }
        }
    }

    private val shader = if (isRuntimeShaderSupported()) RuntimeShader(WAVE) else null

    /** Bends what is written on the glass, in step with that. */
    fun effect(density: Density, size: Size, finger: Offset, press: Float) = shader?.takeIf { !still(press) && size.minDimension > 0f }?.let {
        density.uniforms(size, Offset.Zero, finger, press) { name, v -> put(it, name, v) }
        shaderEffect(it, "content")
    }

    private fun put(shader: RuntimeShader, name: String, v: FloatArray) = when (v.size) {
        1 -> shader.setFloatUniform(name, v[0])
        2 -> shader.setFloatUniform(name, v[0], v[1])
        else -> shader.setFloatUniform(name, v[0], v[1], v[2], v[3])
    }
}

/** A change of color runs through the glass from where it was touched, like ink through water. */
internal class GlassDye {
    private val spread = Animatable(1f, 0.001f)
    private var color: Color? = null
    private var before: Color? = null
    private var waiting = false
    private var shown = Color.Transparent

    fun changedTo(to: Color) {
        if (color != null && color != to) {
            before = shown
            waiting = true
        }
        color = to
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
        val t = if (waiting) 0f else spread.value
        if (old == null || t >= 1f) {
            shown = now
            drawRect(now)
            return@with
        }
        val at = from ?: center
        val soft = 26.dp.toPx()
        val far = maxOf(hypot(at.x, at.y), hypot(size.width - at.x, at.y), hypot(at.x, size.height - at.y), hypot(size.width - at.x, size.height - at.y))
        val whole = far + soft * 2f
        val edge = (whole * t).coerceAtLeast(1f)
        drawRect(Brush.radialGradient(0f to now, ((edge - soft) / edge).coerceIn(0f, 1f) to now, 1f to old, center = at, radius = edge))
    }
}

@Composable
internal fun rememberDye(color: Color): GlassDye {
    val dye = remember { GlassDye() }
    dye.changedTo(color)
    LaunchedEffect(color) { dye.run() }
    return dye
}
