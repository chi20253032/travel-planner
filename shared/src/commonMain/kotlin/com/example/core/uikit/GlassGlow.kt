package com.example.core.uikit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.sin

// Light has no edge: it thins out along a curve that ends flat. A straight ramp shows a line where it begins
// and another one where it ends.

private const val STEPS = 14

/** [color] that has thinned out to nothing at the far end. Nowhere stronger than a straight ramp, so words stay readable. */
internal fun fading(color: Color): Array<Pair<Float, Color>> = Array(STEPS + 1) {
    val t = it / STEPS.toFloat()
    t to color.copy(alpha = color.alpha * (1f - t) * (1f - t))
}

/** A streak of [color] that swells and thins out again. */
internal fun streak(color: Color): Array<Pair<Float, Color>> = Array(STEPS + 1) {
    val t = it / STEPS.toFloat()
    val s = sin(t * PI).toFloat()
    t to color.copy(alpha = color.alpha * s * s)
}

/** [from] up to [begin], and from there without a visible border into [to]. */
internal fun blending(from: Color, to: Color, begin: Float): Array<Pair<Float, Color>> {
    val start = begin.coerceIn(0f, 1f)
    return Array(STEPS + 1) {
        val t = it / STEPS.toFloat()
        (start + (1f - start) * t) to lerp(from, to, t * t * (3f - 2f * t))
    }
}

/**
 * Light that runs out from the finger. It thins out smoothly to nothing, and below it lies the net of bright
 * lines that moving water throws on the ground. A grain finer than one step of brightness hides the steps.
 */
internal const val GLOW = """
uniform float strength;
uniform float radius;
uniform float2 position;
uniform float water;
uniform float cell;
uniform float flow;

float lines(float2 q, float t) {
    float2 u = q + 0.9 * float2(sin(q.y * 1.3 + t), sin(q.x * 1.1 - t * 1.2));
    float a = sin(u.x * 1.7 + t * 0.7) + sin(u.y * 1.9 - t * 0.6) + sin((u.x + u.y) * 1.2 + t);
    float b = 1.0 - min(abs(a) * 0.42, 1.0);
    return b * b * b;
}

half4 main(float2 p) {
    float2 v = p - position;
    float x = length(v) / max(radius, 1.0);
    if (x >= 1.0) return half4(0.0);
    float k = 1.0 - x * x;
    float soft = k * k * k;
    float light = strength * soft;
    if (water > 0.003) {
        // The net is carried outward, and is brightest where two of them cross.
        float2 q = v / cell * (1.0 - 0.22 * flow);
        float net = lines(q, flow * 2.6) * 0.6 + lines(q * 1.37 + float2(3.7, 1.9), 4.0 - flow * 2.1) * 0.6;
        light += water * soft * net * net * smoothstep(0.0, 0.25, x + 0.08);
    }
    float grain = fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
    return half4(half(clamp(light + grain * min(light * 4.0, 1.0) / 255.0, 0.0, 1.0)));
}"""
