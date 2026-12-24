package com.example.core.uikit

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LiquidGlassTokens
import com.example.core.designsystem.LocalLiquidGlassTokens
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private fun hueOf(c: Color): Float {
    val hi = max(c.red, max(c.green, c.blue))
    val d = hi - min(c.red, min(c.green, c.blue))
    if (d < 0.04f) return 225f
    val h = when (hi) {
        c.red -> ((c.green - c.blue) / d).mod(6f)
        c.green -> (c.blue - c.red) / d + 2f
        else -> (c.red - c.green) / d + 4f
    }
    return (h * 60f).mod(360f)
}

/**
 * The colors behind the glass, from the theme's own accents. Glass only shows as glass in front of
 * something with color and edges; the brightness is bounded so text on thin glass stays readable.
 */
internal fun glassPalette(tokens: LiquidGlassTokens): List<Color> {
    val hues = tokens.accentGradient.ifEmpty { listOf(Color(0xFF4F46E5)) }.map(::hueOf)
    val all = listOf(hues[0], hues.getOrElse(1) { hues[0] + 45f }, hues.getOrElse(2) { hues[0] + 90f }, hues[0] - 20f)
    return all.map { hue ->
        val h = hue.mod(360f)
        var c = if (tokens.isDark) Color.hsv(h, 0.74f, 0.62f) else Color.hsv(h, 0.46f, 1f)
        val limit = if (tokens.isOled) 0.025f else 0.06f
        while (if (tokens.isDark) c.luminance() > limit else c.luminance() < 0.6f) {
            c = lerp(c, if (tokens.isDark) Color.Black else Color.White, 0.06f)
        }
        c
    }
}

/** Broad ribbons with clear edges: what the lenses bend. [phase] runs from 0 to 2π, or stands still. */
@Composable
internal fun GlassWallpaper(phase: () -> Float) {
    val tokens = LocalLiquidGlassTokens.current
    val colors = remember(tokens) { glassPalette(tokens) }
    val dark = tokens.isDark
    val far = if (tokens.isOled) Color.Black else lerp(colors[0], if (dark) Color.Black else Color.White, 0.45f)
    Box(
        Modifier.fillMaxSize().drawWithCache {
            val ground = Brush.linearGradient(listOf(far, colors[1], colors[2]), Offset.Zero, Offset(size.width, size.height))
            val base = if (tokens.isOled) Brush.linearGradient(listOf(Color.Black, Color.Black)) else ground
            val ribbon = Path()
            val edge = Path()
            val rim = Color.White.copy(alpha = if (dark) 0.16f else 0.75f)
            val thin = Stroke(1.5.dp.toPx())
            onDrawBehind {
                drawRect(base)
                if (size.width < 2f || size.height < 2f) return@onDrawBehind
                val turn = phase()
                val steps = 48
                repeat(6) { i ->
                    val y0 = size.height * (0.02f + i * 0.17f)
                    val swing = size.height * (0.045f + 0.012f * (i % 3))
                    val thick = size.height * (0.075f + 0.02f * (i % 2))
                    fun top(x: Float) = y0 + swing * sin(2f * PI.toFloat() * x * (0.75f + 0.12f * i) + i * 1.7f + turn) + size.height * 0.10f * x
                    ribbon.rewind()
                    edge.rewind()
                    for (s in 0..steps) {
                        val x = s / steps.toFloat()
                        if (s == 0) {
                            ribbon.moveTo(0f, top(0f))
                            edge.moveTo(0f, top(0f))
                        } else {
                            ribbon.lineTo(x * size.width, top(x))
                            edge.lineTo(x * size.width, top(x))
                        }
                    }
                    for (s in steps downTo 0) {
                        val x = s / steps.toFloat()
                        ribbon.lineTo(x * size.width, top(x) + thick * (0.7f + 0.5f * x))
                    }
                    ribbon.close()
                    drawPath(ribbon, Brush.horizontalGradient(listOf(colors[(i + 3) % 4], colors[i % 4], colors[(i + 1) % 4])), alpha = 0.92f)
                    drawPath(edge, rim, style = thin)
                }
            }
        }
    )
}
