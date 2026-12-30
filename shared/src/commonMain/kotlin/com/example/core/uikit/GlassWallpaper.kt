package com.example.core.uikit

import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import kotlin.math.ceil
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Canvas
import com.example.core.platform.PlatformPhotoImage
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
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
import kotlin.math.cos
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

/** Mixes [c] with black or white until its luminance is [target]. */
internal fun toLuminance(c: Color, target: Float): Color {
    val toward = if (c.luminance() > target) Color.Black else Color.White
    var low = 0f
    var high = 1f
    repeat(12) {
        val mid = (low + high) / 2f
        val l = lerp(c, toward, mid).luminance()
        if (if (toward == Color.White) l < target else l > target) low = mid else high = mid
    }
    return lerp(c, toward, high)
}

/** One color of the wallpaper on its shaded and on its lit side. */
private class Tone(val deep: Color, val lit: Color)

private fun tones(tokens: LiquidGlassTokens): List<Tone> {
    val hues = tokens.accentGradient.ifEmpty { listOf(Color(0xFF4F46E5)) }.map(::hueOf)
    val main = hues[0]
    // Neighbors of the main accent, and the second accent once, as a counterpoint.
    return listOf(main, main - 28f, main - 62f, hues.getOrElse(1) { main + 60f }).mapIndexed { i, hue ->
        val h = hue.mod(360f)
        // The counterpoint is quieter, or it would shout next to the others: nearly pearl by day, plum by night.
        val s = if (i != 3) 1f else if (tokens.isDark) 0.72f else 0.30f
        when {
            tokens.isOled -> Tone(toLuminance(Color.hsv(h, 0.95f, 0.5f), 0.004f), toLuminance(Color.hsv(h, 0.86f * s, 0.9f), 0.08f * s))
            tokens.isDark -> Tone(toLuminance(Color.hsv(h, 0.95f, 0.5f), 0.010f), toLuminance(Color.hsv(h, 0.84f * s, 0.95f), 0.13f * s))
            else -> Tone(toLuminance(Color.hsv(h, 0.86f * s, 0.96f), if (i == 3) 0.46f else 0.24f), toLuminance(Color.hsv(h, 0.40f * s, 1f), if (i == 3) 0.84f else 0.68f))
        }
    }
}

/**
 * The colors text on glass has to be readable in front of: the darkest of a light wallpaper and the
 * brightest of a dark one. Glass only shows as glass in front of depth and edges, so the range is wide.
 */
internal fun glassPalette(tokens: LiquidGlassTokens): List<Color> =
    tones(tokens).map { if (tokens.isDark) it.lit else it.deep }

/** Center and radius in parts of the window's width and height, the tone, and where the light falls from. */
private class Disc(val x: Float, val y: Float, val r: Float, val tone: Int, val light: Float)

private val DISCS = listOf(
    Disc(1.02f, 0.10f, 0.74f, 1, 0.9f),
    Disc(-0.12f, 0.36f, 0.72f, 2, -0.6f),
    Disc(0.98f, 0.60f, 0.62f, 0, 2.5f),
    Disc(0.10f, 0.86f, 0.66f, 3, -0.9f),
    Disc(1.06f, 1.04f, 0.58f, 2, -2.2f)
)

private class PaperToKeep(val size: Size, val density: Density, val direction: LayoutDirection, val paint: DrawScope.(Path) -> Unit)

private class KeptPaper(val of: PaperToKeep, val picture: ImageBitmap)

/**
 * Large overlapping discs, lit from one side, with streaks of light and a fine bright rim: calm enough to
 * put an app on, with depth and long clear edges for the lenses to bend. [phase] runs from 0 to 2π, or stands [still].
 */
@Composable
internal fun GlassWallpaper(still: Boolean = false, phase: () -> Float) {
    val tokens = LocalLiquidGlassTokens.current
    val tones = remember(tokens) { tones(tokens) }
    val dark = tokens.isDark
    val sky = LocalGlassSky.current
    val runs = rainRuns()
    // The phone keeps the layer it lies in. Elsewhere what stands still is painted once, beside the work of the
    // screen and only when the window has its size, and is just copied from then on.
    val kept = remember { mutableStateOf<KeptPaper?>(null) }
    var wanted by remember { mutableStateOf<PaperToKeep?>(null) }
    if (still && !KEEPS_LAYERS) LaunchedEffect(wanted) {
        val it = wanted ?: return@LaunchedEffect
        delay(400)
        kept.value = withContext(Dispatchers.Default) {
            val picture = ImageBitmap(ceil(it.size.width).toInt(), ceil(it.size.height).toInt())
            CanvasDrawScope().draw(it.density, it.direction, Canvas(picture), it.size) { it.paint(this, Path()) }
            KeptPaper(it, picture)
        }
    }
    Box(
        Modifier.fillMaxSize().drawWithCache {
            val ground = if (tokens.isOled) Brush.linearGradient(listOf(Color.Black, tones[0].deep, Color.Black))
            else Brush.linearGradient(
                listOf(tones[0].lit, if (dark) tones[1].deep else tones[1].lit, tones[0].deep, tones[1].deep),
                Offset.Zero, Offset(size.width, size.height)
            )
            val clip = Path()
            val rim = 1.2.dp.toPx()
            val wash = skyWash(sky, tokens, drops = sky.rain && !runs)
            val paint: DrawScope.(Path) -> Unit = paint@{ clip ->
                drawRect(ground)
                if (size.width < 2f || size.height < 2f) return@paint
                val turn = phase()
                // Round on a phone, and still spread over a wide window.
                val unit = minOf(size.width, size.height * 0.62f)
                DISCS.forEachIndexed { i, disc ->
                    val tone = tones[disc.tone]
                    val radius = disc.r * unit
                    val center = Offset(
                        size.width * disc.x + unit * 0.05f * sin(turn + i * 1.3f),
                        size.height * disc.y + unit * 0.04f * cos(turn + i * 2.1f)
                    )
                    val toLight = Offset(cos(disc.light), sin(disc.light))
                    // What lies below falls into shadow along the rim.
                    drawCircle(
                        Brush.radialGradient(
                            *blending(Color.Black.copy(alpha = if (dark) 0.42f else 0.16f), Color.Black.copy(alpha = 0f), 0.86f),
                            center = center, radius = radius * 1.14f
                        ),
                        radius * 1.14f, center
                    )
                    drawCircle(
                        Brush.linearGradient(
                            0f to tone.lit, 0.45f to lerp(tone.lit, tone.deep, 0.45f), 1f to tone.deep,
                            start = center + toLight * radius, end = center - toLight * radius
                        ),
                        radius, center
                    )
                    clip.rewind()
                    clip.addOval(Rect(center, radius))
                    clipPath(clip) {
                        rotate(-34f + i * 9f, center) {
                            // Light through a blind: soft bars of different width.
                            for (bar in 0..1) {
                                val top = center.y + radius * (-0.70f + bar * 0.80f)
                                val high = radius * (0.62f - 0.20f * bar)
                                drawRect(
                                    Brush.verticalGradient(
                                        *streak(tone.lit.copy(alpha = if (dark) 0.40f else 0.45f)),
                                        startY = top, endY = top + high
                                    ),
                                    Offset(center.x - radius, top), Size(radius * 2f, high)
                                )
                            }
                        }
                    }
                    drawCircle(
                        Brush.linearGradient(
                            0f to Color.White.copy(alpha = if (dark) 0.34f else 0.85f), 0.5f to Color.White.copy(alpha = 0.10f), 1f to Color.White.copy(alpha = if (dark) 0.14f else 0.40f),
                            start = center + toLight * radius, end = center - toLight * radius
                        ),
                        radius - rim / 2f, center, style = Stroke(rim)
                    )
                }
                wash()
            }
            val own = if (still && !KEEPS_LAYERS && size.width >= 2f && size.height >= 2f) PaperToKeep(size, Density(density, fontScale), layoutDirection, paint) else null
            wanted = own
            onDrawBehind {
                val picture = kept.value
                if (own != null && picture?.of === own) drawImage(picture.picture) else paint(clip)
            }
        }
    )
}

/** A photo of the trip to lie behind the glass, or null for the drawn wallpaper. */
val LocalGlassPicture = staticCompositionLocalOf<String?> { null }

@Composable
internal fun GlassPictureOrWallpaper(photos: Boolean) {
    // Mixed with others it is drawn as ever, to the last dot.
    GlassWallpaper(still = photos) { 0f }
    val picture = LocalGlassPicture.current
    // Until it has loaded, or where it cannot be, the drawn one shows.
    if (photos && picture != null) PlatformPhotoImage(picture, null, Modifier.fillMaxSize())
}
