package com.example.core.uikit

import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun Modifier.progress(value: Float) = semantics(mergeDescendants = true) {
    progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
}

@Composable
internal fun rememberTurn(millis: Int): () -> Float {
    val turn = rememberInfiniteTransition(label = "glass_cycle")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = "glass_cycle")
    return remember(turn) { { turn.value } }
}

/** A tube of clear glass that a shining liquid rises in: the light gathers behind the liquid, and its front creeps up the wall. */
@Composable
internal fun GlassTube(target: Float, value: () -> Float, modifier: Modifier, height: Dp, color: Color) =
    Vessel(value, modifier.progress(target).fillMaxWidth().height(height.coerceAtLeast(10.dp)), color, ring = false) { minOf(size.height, 12.dp.toPx()) }

/** [GlassTube] bent into a ring. */
@Composable
internal fun GlassRing(target: Float, value: () -> Float, modifier: Modifier, size: Dp, color: Color) =
    Vessel(value, modifier.progress(target).size(size), color, ring = true) { (this.size.minDimension * 0.14f).coerceIn(4.dp.toPx(), 11.dp.toPx()) }

@Composable
private fun Vessel(value: () -> Float, modifier: Modifier, color: Color, ring: Boolean, wide: CacheDrawScope.() -> Float) {
    val dark = com.example.core.designsystem.LocalLiquidGlassTokens.current.isDark
    val cycle = rememberTurn(if (ring) 3200 else 2600)
    val light = LocalGlassLight.current
    Box(
        modifier.movesAlone().drawWithCache {
            val across = wide()
            val shader = RuntimeShader(VESSEL)
            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("wide", across)
            shader.setFloatUniform("ring", if (ring) 1f else 0f)
            shader.setFloatUniform("dark", if (dark) 1f else 0f)
            shader.setFloatUniform("hue", color.red, color.green, color.blue)
            onDrawBehind {
                val away = light() * 0.017453292f
                val filled = value().coerceIn(0f, 1f)
                shader.setFloatUniform("filled", filled)
                // Where there is no water nothing moves, and nothing is painted anew.
                shader.setFloatUniform("turn", if (filled > 0f) cycle() * 6.2831855f else 0f)
                shader.setFloatUniform("light", cos(away), sin(away))
                drawRect(ShaderBrush(shader.asComposeShader()))
            }
        }
    )
}

internal const val VESSEL = """
uniform float2 size;
uniform float wide;
uniform float ring;
uniform float dark;
uniform float3 hue;
uniform float filled;
uniform float turn;
uniform float2 light;

half4 main(float2 p) {
    float half_ = wide * 0.5;
    float2 m = size * 0.5;
    float along;
    float whole;
    float2 q;
    if (ring > 0.5) {
        float2 v = p - m;
        float l = max(length(v), 0.001);
        float mid = min(m.x, m.y) - half_ - 1.0;
        float angle = atan(v.x, -v.y);
        if (angle < 0.0) angle += 6.2831853;
        along = angle * mid;
        whole = 6.2831853 * mid;
        q = v / l * (l - mid) / half_;
    } else {
        along = p.x;
        whole = size.x;
        q = float2(p.x - clamp(p.x, half_, size.x - half_), p.y - m.y) / half_;
    }
    // How far from the middle of the tube, and to which side.
    float r = length(q);
    float cover = clamp((1.0 - r) * half_ + 0.5, 0.0, 1.0);
    if (cover <= 0.0) return half4(0.0);
    float side = dot(q, float2(cos(1.15), sin(1.15)));
    float wall = smoothstep(0.66, 1.0, r);

    // Empty glass: in shadow above, and the light that went through it gathers below.
    float dusk = mix(0.15, 0.40, dark) * (0.55 + 0.45 * wall) * clamp(0.75 - side * 0.7, 0.0, 1.0);
    float glow = mix(0.55, 0.20, dark) * clamp(side, 0.0, 1.0) * (0.4 + 0.6 * wall);
    float3 c = float3(glow);
    float a = dusk + glow * (1.0 - dusk);

    if (filled > 0.0) {
        // Water is clear: a dark color is let shine.
        float3 water = hue * max(1.0, 0.70 / max(max(hue.r, max(hue.g, hue.b)), 0.05));
        float inner = clamp((0.86 - r) * half_ + 0.5, 0.0, 1.0);
        float end = max(filled * whole, wide);
        // The front creeps up the wall, and swings.
        float across = clamp(ring > 0.5 ? (length(p - m) - min(m.x, m.y) + half_ + 1.0) / half_ : q.y, -1.0, 1.0);
        float front = end - half_ * 0.55 + half_ * (0.70 * across * across + 0.34 * across * sin(turn));
        float back = half_ * (1.0 - sqrt(max(1.0 - across * across, 0.0)));
        float full = step(0.999, filled);
        float in_ = inner * max(clamp(front - along + 0.5, 0.0, 1.0) * mix(clamp(along - back + 0.5, 0.0, 1.0), 1.0, 1.0 - ring), full);
        // A round tube of water is a lens: dark where the light comes from, and bright on the other side.
        float focus = smoothstep(-0.55, 0.75, side);
        float3 deep = mix(water * 0.70, mix(water, float3(1.0), 0.30), focus);
        float s = along / wide;
        float net = 0.5 + 0.5 * sin(s * 1.9 + side * 2.2 + 1.4 * sin(s * 0.8 - turn) + turn);
        deep += float3(net * net * net * 0.26 * smoothstep(-0.2, 0.6, side) * (1.0 - wall));
        float skin = (1.0 - full) * clamp(1.0 - abs(front - along - 0.8) / max(wide * 0.12, 1.0), 0.0, 1.0);
        deep = mix(deep, float3(1.0), skin * 0.45);
        c = mix(c, min(deep, float3(1.0)), in_);
        a = mix(a, 1.0, in_);
        c = mix(c, c + water * 0.30 * wall * (1.0 - in_) * step(along, front), 1.0 - full);
    }
    // Light on the outside of the glass: a clear streak towards it, and a faint one opposite.
    float lit = -dot(q, float2(0.5, 0.86));
    float above = (lit - 0.52) / 0.15;
    float below = (lit + 0.78) / 0.13;
    float streak = exp(-above * above) * mix(0.72, 0.55, dark) + exp(-below * below) * 0.30;
    float rim = smoothstep(0.80, 1.0, r) * (0.14 + 0.50 * pow(abs(dot(q / max(r, 0.001), light)), 1.6)) * mix(1.0, 0.7, dark);
    float shine = clamp(streak * (1.0 - wall * 0.5) + rim, 0.0, 1.0);
    c = c * (1.0 - shine) + float3(shine);
    a = a + shine * (1.0 - a);
    c = min(c, float3(a));
    return half4(half3(c), half(a)) * half(cover);
}"""

private const val DROPS = """
uniform float2 size;
uniform float turn;
layout(color) uniform half4 color;

float join(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float drops(float2 p) {
    float u = size.y;
    float a = turn * 6.2831853;
    float2 m = size * 0.5;
    float d = length(p - m - u * 0.27 * float2(cos(a), sin(a))) - u * 0.155;
    d = join(d, length(p - m - u * 0.27 * float2(cos(a * 2.0 + 2.1), sin(a * 2.0 + 2.1))) - u * 0.125, u * 0.16);
    d = join(d, length(p - m - u * 0.10 * float2(sin(a), cos(a * 2.0))) - u * 0.135, u * 0.16);
    return d;
}

half4 main(float2 p) {
    float d = drops(p);
    float cover = clamp(0.5 - d, 0.0, 1.0);
    if (cover <= 0.0) return half4(0.0);
    float2 n = float2(drops(p + float2(1.0, 0.0)) - d, drops(p + float2(0.0, 1.0)) - d);
    float rim = smoothstep(-size.y * 0.11, 0.0, d);
    float lit = pow(max(dot(n, normalize(float2(-0.6, -0.8))), 0.0), 2.0) * rim;
    float back = pow(max(dot(n, normalize(float2(0.6, 0.8))), 0.0), 3.0) * rim;
    half3 body = mix(color.rgb, half3(1.0), half(0.30 * (1.0 - rim)));
    half3 c = body + half3(half(lit * 0.75 + back * 0.35));
    float a = cover * mix(0.72, 0.98, rim);
    return half4(min(c, half3(1.0)) * half(a), half(a));
}"""

/** Drops of glass that run together and part again while something is loading. */
@Composable
internal fun GlassDrops(modifier: Modifier, color: Color) {
    val cycle = rememberTurn(2800)
    val shader = remember { if (isRuntimeShaderSupported()) RuntimeShader(DROPS) else null }
    Box(
        modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }.movesAlone().drawBehind {
            val turn = cycle()
            if (shader != null) {
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("turn", turn)
                shader.setColorUniform("color", color)
                drawRect(ShaderBrush(shader.asComposeShader()))
            } else {
                val a = turn * 2 * PI.toFloat()
                drawCircle(color, size.height * 0.155f, center + Offset(cos(a), sin(a)) * (size.height * 0.27f))
                drawCircle(color, size.height * 0.125f, center + Offset(cos(a * 2 + 2.1f), sin(a * 2 + 2.1f)) * (size.height * 0.27f))
                drawCircle(color, size.height * 0.135f, center + Offset(sin(a), cos(a * 2)) * (size.height * 0.10f))
            }
        }
    )
}

/** Shows messages as a drop that lets go of the bar at the top, spreads and is drawn in again. */
@Composable
internal fun GlassSnackbars(state: SnackbarHostState, modifier: Modifier, bar: @Composable (SnackbarData) -> Unit) {
    val current = state.currentSnackbarData
    val access = LocalAccessibilityManager.current
    LaunchedEffect(current) {
        if (current != null) {
            val action = current.visuals.actionLabel != null
            val base = when (current.visuals.duration) {
                SnackbarDuration.Short -> 4_000L
                SnackbarDuration.Long -> 10_000L
                SnackbarDuration.Indefinite -> Long.MAX_VALUE
            }
            delay(access?.calculateRecommendedTimeoutMillis(base, containsIcons = true, containsText = true, containsControls = action) ?: base)
            current.dismiss()
        }
    }
    var shown by remember { mutableStateOf<SnackbarData?>(null) }
    val growth = remember { Animatable(0f) }
    LaunchedEffect(current) {
        if (shown != null && shown !== current) growth.animateTo(0f, spring(1f, 700f, 0.001f))
        shown = current
        if (current != null) growth.animateTo(1f, spring(0.50f, 260f, 0.001f))
    }
    val progress = remember { { growth.value } }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val dark = com.example.core.designsystem.LocalLiquidGlassTokens.current.isDark
    Box(modifier) {
        shown?.let { data ->
            key(data) {
                var home by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
                val morph = remember {
                    GlassMorph(progress, { home }, haste = { growth.velocity }) { home?.takeIf { it.isAttached }?.size?.let { with(density) { Rect(it.width * 0.28f, -36.dp.toPx(), it.width * 0.72f, -12.dp.toPx()) } } }
                }
                CompositionLocalProvider(LocalGlassMorph provides morph) {
                    Box(
                        Modifier
                            .positioned { home = it }
                            .semantics {
                                liveRegion = LiveRegionMode.Polite
                                dismiss { data.dismiss(); true }
                            }
                    ) {
                        LocalGlassBackdrop.current?.let { GooGlass(morph, it, null, dark) }
                        bar(data)
                    }
                }
            }
        }
    }
}
