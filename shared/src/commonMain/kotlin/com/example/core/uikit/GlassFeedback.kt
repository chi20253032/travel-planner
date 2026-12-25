package com.example.core.uikit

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
private fun rememberCycle(millis: Int): () -> Float {
    val turn = rememberInfiniteTransition(label = "glass_cycle")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = "glass_cycle")
    return remember(turn) { { turn.value } }
}

/** A tube of clear glass that a shining liquid rises in; a glint runs through it and its front swings. */
@Composable
internal fun GlassTube(target: Float, value: () -> Float, modifier: Modifier, height: Dp, color: Color) {
    val dark = com.example.core.designsystem.LocalLiquidGlassTokens.current.isDark
    val cycle = rememberCycle(2600)
    Box(
        modifier.progress(target).fillMaxWidth().height(height.coerceAtLeast(10.dp)).movesAlone().drawWithCache {
            val high = minOf(size.height, 11.dp.toPx())
            val top = (size.height - high) / 2f
            val round = CornerRadius(high / 2f)
            val tube = Path().apply { addRoundRect(RoundRect(Rect(0f, top, size.width, top + high), round)) }
            val hollow = Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = if (dark) 0.42f else 0.16f), Color.White.copy(alpha = if (dark) 0.10f else 0.34f)), top, top + high
            )
            val liquid = Brush.verticalGradient(listOf(lerp(color, Color.White, 0.34f), color, lerp(color, Color.Black, 0.18f)), top, top + high)
            val rim = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.30f else 0.75f), Color.White.copy(alpha = 0.12f)), top, top + high)
            val front = Path()
            onDrawBehind {
                drawPath(tube, hollow)
                val filled = value().coerceIn(0f, 1f)
                if (filled > 0f) clipPath(tube) {
                    val t = cycle()
                    val swing = high * 0.42f * sin(t * 2 * PI).toFloat() * (1f - filled).coerceAtMost(0.15f) / 0.15f
                    val end = (size.width * filled).coerceAtLeast(high)
                    front.rewind()
                    front.moveTo(0f, top)
                    front.lineTo(end - high / 2f + swing, top)
                    front.quadraticTo(end + high * 0.35f, top + high / 2f, end - high / 2f - swing, top + high)
                    front.lineTo(0f, top + high)
                    front.close()
                    drawPath(front, liquid)
                    clipPath(front) {
                        val glint = -size.width * 0.2f + (end + size.width * 0.4f) * t
                        drawRect(
                            Brush.horizontalGradient(
                                *streak(Color.White.copy(alpha = 0.46f)),
                                startX = glint - size.width * 0.16f, endX = glint + size.width * 0.16f
                            ),
                            Offset(0f, top), Size(size.width, high)
                        )
                    }
                }
                // Light along the upper side of the tube.
                drawRoundRect(
                    Color.White.copy(alpha = if (dark) 0.26f else 0.50f), Offset(high * 0.55f, top + high * 0.17f),
                    Size((size.width - high * 1.1f).coerceAtLeast(0f), high * 0.15f), CornerRadius(high)
                )
                drawPath(tube, rim, style = Stroke(0.75.dp.toPx()))
            }
        }
    )
}

private const val GLINTS = 12

/** [GlassTube] bent into a ring. */
@Composable
internal fun GlassRing(target: Float, value: () -> Float, modifier: Modifier, size: Dp, color: Color) {
    val dark = com.example.core.designsystem.LocalLiquidGlassTokens.current.isDark
    val cycle = rememberCycle(3200)
    Box(
        modifier.progress(target).size(size).movesAlone().drawBehind {
            val wide = (this.size.minDimension * 0.12f).coerceIn(3.dp.toPx(), 9.dp.toPx())
            val inset = wide / 2f + 1.dp.toPx()
            val area = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val at = Offset(inset, inset)
            fun ring(from: Float, sweep: Float, c: Color, w: Float, o: Offset = Offset.Zero) =
                drawArc(c, from, sweep, false, at + o, area, style = Stroke(w, cap = StrokeCap.Round))
            ring(0f, 360f, Color.White.copy(alpha = if (dark) 0.16f else 0.60f), wide + 1.5.dp.toPx())
            ring(0f, 360f, Color.Black.copy(alpha = if (dark) 0.34f else 0.13f), wide)
            val sweep = 360f * value().coerceIn(0f, 1f)
            if (sweep > 0f) {
                ring(-90f, sweep, lerp(color, Color.Black, 0.14f), wide)
                ring(-90f, sweep, color, wide * 0.80f, Offset(0f, -wide * 0.06f))
                ring(-90f, sweep, lerp(color, Color.White, 0.42f), wide * 0.26f, Offset(0f, -wide * 0.16f))
                val glint = (sweep + 60f) * cycle() - 30f
                // Shorter and shorter pieces on top of each other: bright in the middle and gone at both ends.
                for (piece in 1..GLINTS) {
                    val long = 54f * piece / GLINTS
                    val start = (glint - long / 2).coerceIn(0f, sweep)
                    val end = (glint + long / 2).coerceIn(0f, sweep)
                    if (end > start) ring(-90f + start, end - start, Color.White.copy(alpha = 0.56f / GLINTS), wide * 0.5f)
                }
            }
        }
    )
}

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
    val cycle = rememberCycle(2800)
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

/** Shows messages as a drop that rises from the bottom, spreads into a bar and runs together again. */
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
    val dark = com.example.core.designsystem.LocalLiquidGlassTokens.current.isDark
    Box(modifier) {
        shown?.let { data ->
            key(data) {
                var home by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
                val morph = remember {
                    GlassMorph(progress, { home }, haste = { growth.velocity }) { home?.takeIf { it.isAttached }?.size?.let { Rect(Offset(it.width / 2f, it.height + 60f), 44f) } }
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
