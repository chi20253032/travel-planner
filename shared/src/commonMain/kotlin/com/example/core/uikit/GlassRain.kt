package com.example.core.uikit

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlinx.coroutines.delay

/**
 * Rain on a window. Small drops cling to the pane; larger ones gather, let go, run a little way and stick again,
 * and leave a wet track with beads behind them. Each is a lens: what lies behind stands in it upside down.
 * Only the drops are painted, everything between them stays as it is.
 */
private const val RAIN = """
uniform shader content;
uniform float2 area;
uniform float time;
uniform float dp;
uniform float lean;
uniform float lit;
uniform float3 light;

float one(float n) { return fract(sin(n * 91.345) * 4758.5453); }
float2 two(float2 c) {
    float n = dot(c, float2(27.17, 111.73));
    return fract(sin(float2(n, n + 19.19)) * float2(4758.5453, 2747.3127));
}

// The bend of a drop at v from its middle in xy, its light in z, and how much of it covers this dot in w.
float4 bead(float2 v, float r) {
    float2 q = v / float2(r, r * 1.16);
    q.x *= 1.0 + 0.30 * clamp(-q.y, 0.0, 1.0);
    float l = length(q);
    if (l > 1.2) return float4(0.0);
    float cover = 1.0 - smoothstep(1.0 - 1.1 / r, 1.0 + 0.3 / r, l);
    float2 s = q - float2(-0.34, -0.42);
    float spot = exp(-dot(s, s) * 26.0);
    float below = smoothstep(0.30, 1.0, l) * clamp(dot(q, float2(0.5, 0.87)), 0.0, 1.0);
    float above = smoothstep(0.60, 1.0, l) * clamp(dot(q, float2(-0.5, -0.87)), 0.0, 1.0);
    return float4(-q * (0.45 + 0.55 * l * l), spot + 0.50 * below - 0.34 * above, cover);
}

half4 main(float2 p) {
    float c = cos(lean);
    float s = sin(lean);
    float2 mid = area * 0.5;
    float2 o = p - mid;
    // In a tilted window the rain runs down where down is now.
    float2 q = float2(c * o.x + s * o.y, -s * o.x + c * o.y) + mid;
    float4 found = float4(0.0);

    for (int i = 0; i < 3; i++) {
        float k = float(i);
        float cell = (21.0 + 17.0 * k) * dp;
        float2 g = floor(q / cell + k * 0.37);
        float2 h = two(g + k * 57.0);
        if (one(g.x * 3.1 + g.y * 7.7 + k * 5.3) < 0.52) continue;
        float r = max(cell * (0.055 + 0.15 * h.x * h.y), 0.9 * dp);
        float4 d = bead(q - (g - k * 0.37 + 0.28 + 0.44 * h) * cell, r);
        if (d.w > found.w) found = d;
    }

    float high = area.y + 260.0 * dp;
    for (int i = 0; i < 3; i++) {
        float k = float(i);
        float w = (61.0 + 34.0 * k) * dp;
        float col = floor(q.x / w + k * 0.5);
        float seed = one(col * 1.7 + k * 31.3);
        float s2 = one(seed * 61.0 + 3.0);
        // It sticks, gathers and lets go: most of the time it does not move at all.
        float beat = time * (0.16 + 0.17 * s2) + seed * 23.0;
        float t = fract(beat);
        float go = smoothstep(0.52, 1.0, t);
        float quick = 4.0 * go * (1.0 - go);
        float way = (floor(beat) + go) * (0.11 + 0.15 * s2) + seed * 7.0;
        float y = fract(way) * high - 90.0 * dp;
        float middle = (col - k * 0.5 + 0.5) * w;
        float r = (4.6 + 4.8 * seed) * dp;
        float2 at = float2(middle + 5.0 * dp * sin(y / (37.0 * dp) + seed * 40.0), y);
        float2 v = q - at;
        v.y *= 1.0 - 0.20 * quick;
        float4 d = bead(v, r);

        float up = at.y - q.y;
        float tail = (70.0 + 110.0 * s2) * dp;
        if (d.w < 0.5 && up > 0.0 && up < tail) {
            float x = q.x - (middle + 5.0 * dp * sin(q.y / (37.0 * dp) + seed * 40.0));
            float left = 1.0 - up / tail;
            float thin = r * (0.30 + 0.34 * left);
            float wet = (1.0 - smoothstep(thin * 0.7, thin, abs(x))) * left * 0.80;
            if (wet > d.w) d = float4(-0.42 * x / thin, 0.0, 0.10 * (x / thin) + 0.05, wet);
            float row = floor(q.y / (15.0 * dp));
            float b = one(row * 1.3 + col * 5.1 + k);
            float4 e = bead(float2(x - (b - 0.5) * r * 0.7, q.y - (row + 0.5) * 15.0 * dp), r * (0.16 + 0.24 * b) * smoothstep(0.0, 0.2, left));
            if (b > 0.35 && e.w > d.w) d = e;
        }
        if (d.w > found.w) found = d;
    }

    if (found.w < 0.004) return half4(0.0);
    float2 bend = float2(c * found.x - s * found.y, s * found.x + c * found.y) * 34.0 * dp;
    float2 seen = clamp(p + bend, float2(1.0), area - 1.0);
    float3 rgb = float3(content.eval(seen).rgb);
    // The colors part a little, as in every thick lens.
    rgb.r = float(content.eval(clamp(seen + bend * 0.07, float2(1.0), area - 1.0)).r);
    rgb.b = float(content.eval(clamp(seen - bend * 0.07, float2(1.0), area - 1.0)).b);
    rgb = clamp(rgb + light * lit * found.z, 0.0, 1.0);
    return half4(half3(rgb), 1.0) * half(found.w);
}"""

internal val RAIN_SHADER = RAIN

/** True where drops run down the window in front of the wallpaper, so that none have to be painted on it. */
@Composable
internal fun rainRuns(): Boolean = LocalGlassSky.current.rain && isPureStyle() && isRuntimeShaderSupported()

/**
 * The drops on the window [stage] is seen through. They lie behind every card and are no part of what the cards
 * bend: so nothing but this one layer is painted while they run, thirty times a second, and not at all once
 * nobody has touched the screen for a while.
 */
@Composable
internal fun RainOnWindow(stage: StageLayer, modifier: Modifier) {
    val shader = remember { RuntimeShader(RAIN) }
    val sky = LocalGlassSky.current
    val dark = LocalLiquidGlassTokens.current.isDark
    val flow = LocalFlowingLight.current
    var time by remember { mutableFloatStateOf(37f) }
    LaunchedEffect(Unit) {
        if (!moves()) return@LaunchedEffect
        val opened = withFrameNanos { it }
        var last = opened
        while (true) {
            delay(FRAME_MS)
            val now = withFrameNanos { it }
            val busy = UiActivity.featureOpen || (UiActivity.millisSinceTouch > RESTS_AFTER_MS && now - opened > RESTS_AFTER_MS * 1_000_000L)
            if (busy) delay(300)
            else time = (time + ((now - last) / 1e9f).coerceIn(0f, 0.1f)).let { if (it > 4000f) it - 3963f else it }
            last = now
        }
    }
    Box(
        modifier.graphicsLayer {
            if (size.minDimension < 2f) return@graphicsLayer
            shader.setFloatUniform("area", size.width, size.height)
            shader.setFloatUniform("time", time)
            shader.setFloatUniform("dp", 1.dp.toPx())
            // The light rests at 45 degrees while the phone stands upright.
            shader.setFloatUniform("lean", ((sky.angle - flow()) * 0.017453292f * 0.55f).coerceIn(-0.6f, 0.6f))
            shader.setFloatUniform("lit", if (dark) 0.34f else 0.62f)
            sky.on(androidx.compose.ui.graphics.Color.White, 0.4f).let { shader.setFloatUniform("light", it.red, it.green, it.blue) }
            renderEffect = shaderEffect(shader, "content")
            clip = true
        }.drawBehind { if (stage.drawn) drawLayer(stage.graphicsLayer) }
    )
}

private const val FRAME_MS = 24L
private const val RESTS_AFTER_MS = 30_000L
