package com.example.core.uikit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.platform.platformCurrentTimeMillis
import com.example.core.platform.platformPlayHaptic
import com.example.domain.StreamLevel
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlin.math.cos
import kotlin.math.sin

// Water that shows how far something has come: it fills the tube beside the plan of a day, and runs over where all is done.

/** One part of an upright glass tube with a bulb at the stop. What is above and below continues it. */
internal const val STREAM = """
uniform float2 size;
uniform float half_;
uniform float bulb;
uniform float top;
uniform float bottom;
uniform float filled;
uniform float turn;
uniform float dark;
uniform float3 hue;
uniform float2 light;

float2 wide(float2 p) {
    // The distance to the wall, and how wide the tube is here.
    float2 m = size * 0.5;
    float tube = length(float2(p.x - m.x, p.y - clamp(p.y, top + half_, max(bottom - half_, top + half_)))) - half_;
    float drop = length(p - m) - bulb;
    float k = half_ * 1.6;
    float h = max(k - abs(tube - drop), 0.0) / k;
    float d = min(tube, drop) - h * h * k * 0.25;
    return float2(d, mix(half_, bulb, smoothstep(bulb * 1.5, 0.0, abs(p.y - m.y))));
}

half4 main(float2 p) {
    float2 w = wide(p);
    float d = w.x;
    float cover = clamp(0.5 - d, 0.0, 1.0);
    if (cover <= 0.0) return half4(0.0);
    float2 n = float2(wide(p + float2(1.0, 0.0)).x - wide(p - float2(1.0, 0.0)).x, wide(p + float2(0.0, 1.0)).x - wide(p - float2(0.0, 1.0)).x);
    n = n / max(length(n), 0.001);
    float r = clamp(1.0 + d / w.y, 0.0, 1.0);
    float2 q = n * r;
    float side = dot(q, float2(0.86, 0.51));
    float wall = smoothstep(0.62, 1.0, r);

    float dusk = mix(0.15, 0.40, dark) * (0.55 + 0.45 * wall) * clamp(0.75 - side * 0.7, 0.0, 1.0);
    float glow = mix(0.55, 0.20, dark) * clamp(side, 0.0, 1.0) * (0.4 + 0.6 * wall);
    float3 c = float3(glow);
    float a = dusk + glow * (1.0 - dusk);

    if (filled > 0.0) {
        float3 water = hue * max(1.0, 0.70 / max(max(hue.r, max(hue.g, hue.b)), 0.05));
        float inner = clamp(-d - w.y * 0.14 + 0.5, 0.0, 1.0);
        float across = clamp((p.x - size.x * 0.5) / w.y, -1.0, 1.0);
        float full = step(size.y, filled);
        // The front hangs down in the middle, and swings.
        float front = filled + w.y * (0.35 * (1.0 - across * across) + 0.30 * across * sin(turn));
        float in_ = inner * max(clamp(front - p.y + 0.5, 0.0, 1.0), full);
        float focus = smoothstep(-0.55, 0.75, side);
        float3 deep = mix(water * 0.70, mix(water, float3(1.0), 0.30), focus);
        // Light that runs down with the water.
        float s = p.y / size.y * 6.2831853;
        float net = 0.5 + 0.5 * sin(s * 3.0 + side * 2.2 + 1.3 * sin(s - turn) - turn * 2.0);
        deep += float3(net * net * net * 0.34 * smoothstep(-0.3, 0.6, side) * (1.0 - wall));
        float skin = (1.0 - full) * clamp(1.0 - abs(front - p.y - 0.8) / max(w.y * 0.3, 1.0), 0.0, 1.0);
        deep = mix(deep, float3(1.0), skin * 0.45);
        c = mix(c, min(deep, float3(1.0)), in_);
        a = mix(a, 1.0, in_);
    }
    float lit = -dot(q, float2(0.86, 0.5));
    float above = (lit - 0.52) / 0.16;
    float streak = exp(-above * above) * mix(0.72, 0.55, dark);
    float rim = smoothstep(0.78, 1.0, r) * (0.14 + 0.50 * pow(abs(dot(n, light)), 1.6)) * mix(1.0, 0.7, dark);
    float shine = clamp(streak * (1.0 - wall * 0.5) + rim, 0.0, 1.0);
    c = c * (1.0 - shine) + float3(shine);
    a = a + shine * (1.0 - a);
    c = min(c, float3(a));
    return half4(half3(c), half(a)) * half(cover);
}"""

/** False where the timeline keeps its plain line. */
@Composable
fun streamShown(): Boolean = isPureGlass() && isRuntimeShaderSupported()

/**
 * The part of the tube that belongs to one stop, along the whole height of its row and [gap] beyond, so that the
 * parts of all rows make one tube.
 */
@Composable
fun Modifier.stream(part: StreamLevel, isFirst: Boolean, isLast: Boolean, width: Dp, gap: Dp, color: Color): Modifier {
    if (!streamShown()) return this
    val dark = LocalLiquidGlassTokens.current.isDark
    val light = LocalGlassLight.current
    val shader = remember { RuntimeShader(STREAM) }
    val level = remember { Animatable(part.level, 0.001f) }
    LaunchedEffect(part.level) { level.animateTo(part.level, spring(0.75f, 60f, 0.001f)) }
    // Only the stretch that the water has come to right now moves; all the others are drawn once.
    val turn = if (part.flows) rememberTurn(3000) else null
    return drawBehind {
        val beyond = gap.toPx() / 2f
        // Each part has the middle of its row in the middle, and one pixel in common with the next.
        val area = Size(width.toPx(), size.height + beyond * 2f)
        val half = 3.6.dp.toPx()
        val away = light() * 0.017453292f
        shader.setFloatUniform("size", area.width, area.height)
        shader.setFloatUniform("half_", half)
        shader.setFloatUniform("bulb", 8.2.dp.toPx())
        shader.setFloatUniform("top", if (isFirst) area.height / 2f - half else -half * 6f)
        shader.setFloatUniform("bottom", if (isLast) area.height / 2f + half else area.height + half * 6f)
        shader.setFloatUniform("filled", if (level.value >= 0.999f) area.height * 2f else area.height * level.value.coerceAtLeast(0f))
        shader.setFloatUniform("turn", (turn?.invoke() ?: 0f) * 6.2831855f)
        shader.setFloatUniform("dark", if (dark) 1f else 0f)
        shader.setFloatUniform("hue", color.red, color.green, color.blue)
        shader.setFloatUniform("light", cos(away), sin(away))
        translate(0f, -beyond) { drawRect(ShaderBrush(shader.asComposeShader()), size = area) }
    }
}

/** Water that rises in a card, runs over its rim and falls off in drops, with a light that sweeps through it. */
internal const val OVERFLOW = """
uniform float2 size;
uniform float room;
uniform float radius;
uniform float time;
uniform float unit;
uniform float dark;
uniform float3 hue;

float box(float2 p, float2 h, float r) {
    float2 q = abs(p) - h + float2(r);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

float join(float a, float b, float k) {
    float h = max(k - abs(a - b), 0.0) / k;
    return min(a, b) - h * h * k * 0.25;
}

half4 main(float2 p) {
    float2 inner = size - float2(room * 2.0);
    float2 m = size * 0.5;
    float card = box(p - m, inner * 0.5, radius);
    float rise = smoothstep(0.0, 0.42, time);
    float gone = smoothstep(0.62, 1.0, time);
    // The surface climbs from the lower rim past the upper one.
    float calm = 1.0 - rise * 0.55;
    float wave = unit * 5.0 * calm * (sin(p.x / (unit * 34.0) + time * 17.0) + 0.6 * sin(p.x / (unit * 19.0) - time * 23.0));
    float level = mix(size.y - room + unit * 8.0, room - unit * 10.0, rise) + wave;
    float body = max(card, level - p.y);

    // What runs over clings to the outside of the rim, thicker the further down it has come.
    float spill = smoothstep(0.34, 0.60, time);
    float reached = mix(room - unit * 14.0, size.y - room + unit * 10.0, smoothstep(0.34, 0.66, time));
    float thick = unit * (1.5 + 4.0 * spill + 1.4 * sin(p.y / (unit * 23.0) - time * 21.0)) * (1.0 - gone);
    float skin = max(card - thick * smoothstep(0.0, unit * 26.0, reached - p.y), -(card + unit * 3.0));
    float d = join(body, skin, unit * 7.0);

    // At the lower rim it lets go in drops.
    float fall = clamp((time - 0.50) / 0.50, 0.0, 1.0);
    if (fall > 0.0) {
        for (int i = 0; i < 9; i++) {
            float n = float(i);
            float chance = fract(sin(n * 12.9898 + 4.1) * 43758.5453);
            float late = clamp((fall - chance * 0.45) / 0.55, 0.0, 1.0);
            float2 at = float2(room + inner.x * (0.06 + 0.88 * (n + 0.25 + 0.5 * chance) / 9.0), size.y - room + unit * 3.0 + late * late * (room - unit * 7.0));
            float r = unit * (2.6 + 2.8 * chance) * smoothstep(0.0, 0.25, late) * (1.0 - smoothstep(0.72, 1.0, late));
            if (r > 0.1) d = join(d, length((p - at) * float2(1.0, 0.86)) - r, unit * 6.0);
        }
    }
    float cover = clamp(0.5 - d, 0.0, 1.0);
    if (cover <= 0.0) return half4(0.0);

    // Clear enough inside that the words can be read through it all the time.
    float edge = smoothstep(-unit * 9.0, 0.0, d);
    float outside = smoothstep(-unit, unit, card);
    float2 q = (p - float2(0.0, time * unit * 60.0)) / (unit * 20.0);
    float2 u = q + 0.8 * float2(sin(q.y * 1.3 + time * 9.0), sin(q.x * 1.1 - time * 8.0));
    float net = sin(u.x * 1.6) + sin(u.y * 1.8) + sin((u.x + u.y) * 1.1);
    float shine = 1.0 / (1.0 + 5.0 * net * net);
    // One broad light goes through from one corner to the other.
    float sweep = (p.x + p.y * 0.6) / (size.x + size.y * 0.6) - mix(-0.25, 1.35, smoothstep(0.30, 0.86, time));
    float beam = exp(-sweep * sweep * 60.0);
    float3 rainbow = 0.5 + 0.5 * cos(6.2831853 * (sweep * 2.4 + float3(0.0, 0.33, 0.67)));
    float tint = mix(mix(0.13, 0.20, dark), 0.62, max(edge * 0.8, outside));
    // Water is clear: a dark color is let shine.
    float3 water = mix(hue * max(1.0, 0.82 / max(max(hue.r, max(hue.g, hue.b)), 0.05)), float3(1.0), 0.22);
    float white = clamp(shine * 0.12 + edge * edge * 0.42 + beam * 0.30, 0.0, 1.0);
    float3 light = mix(float3(1.0), rainbow, 0.35 * beam) * white;
    float a = clamp(tint + white * (1.0 - tint), 0.0, 1.0);
    float3 c = min(water * tint * (1.0 - white) + light, float3(a));
    return half4(half3(c), half(a)) * half(cover * (1.0 - gone));
}"""

private val SPILL = 34.dp

/** Lets the card in [content] run over once, at the moment when [done] comes true before the eyes of whoever looks at it. */
@Composable
fun OverflowWhenDone(done: Boolean, color: Color, radius: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (!isPureGlass() || !isRuntimeShaderSupported()) {
        Box(modifier, propagateMinConstraints = true) { content() }
        return
    }
    val scope = rememberCoroutineScope()
    val time = remember { Animatable(1f, 0.0005f) }
    // Kept while the card is scrolled away: what is ticked off further down is celebrated when it comes back.
    var before by rememberSaveable { mutableStateOf(done) }
    val born = remember { platformCurrentTimeMillis() to done }
    val dark = LocalLiquidGlassTokens.current.isDark
    val shader = remember { RuntimeShader(OVERFLOW) }
    LaunchedEffect(done) {
        // While the screen is still loading its things, nothing has been completed.
        if (done && !before && scope.moves() && (born.second || platformCurrentTimeMillis() - born.first > 700)) {
            before = true
            platformPlayHaptic("DROP")
            time.snapTo(0f)
            time.animateTo(1f, tween(2600, easing = LinearEasing))
        }
        before = done
    }
    Box(
        modifier.drawWithContent {
            drawContent()
            val t = time.value
            if (t >= 1f) return@drawWithContent
            val room = SPILL.toPx()
            shader.setFloatUniform("size", size.width + room * 2f, size.height + room * 2f)
            shader.setFloatUniform("room", room)
            shader.setFloatUniform("radius", minOf(radius.toPx(), size.minDimension / 2f))
            shader.setFloatUniform("time", t)
            shader.setFloatUniform("unit", 1.dp.toPx())
            shader.setFloatUniform("dark", if (dark) 1f else 0f)
            shader.setFloatUniform("hue", color.red, color.green, color.blue)
            translate(-room, -room) { drawRect(ShaderBrush(shader.asComposeShader()), Offset.Zero, Size(size.width + room * 2f, size.height + room * 2f)) }
        },
        propagateMinConstraints = true
    ) { content() }
}
