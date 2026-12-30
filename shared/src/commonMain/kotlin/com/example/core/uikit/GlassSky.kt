package com.example.core.uikit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LiquidGlassTokens
import com.example.data.prefs.WindowWeather
import com.example.domain.TripDay
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The light outside, which falls into the glass: its color, how much of it there is, and where it comes from.
 * And what the window shows of the weather: running drops, falling snow, ice at its frame, breath on the pane, stars.
 */
@Immutable
data class GlassSky(
    val light: Color, val strength: Float, val angle: Float,
    val rain: Boolean = false, val snow: Boolean = false, val ice: Boolean = false, val fog: Boolean = false, val stars: Float = 0f
) {

    /** White light, colored as far as there is any of this one. */
    fun on(white: Color, part: Float = 1f): Color = lerp(white, light, (strength * part).coerceIn(0f, 1f)).copy(alpha = white.alpha)

    companion object {
        val NONE = GlassSky(Color.White, 0f, 45f)

        private class Hour(val minute: Int, val light: Color, val strength: Float, val angle: Float)

        private val NIGHT = Color(0xFFBCCBFF)
        private val HOURS = listOf(
            Hour(0, NIGHT, 0.60f, 45f),
            Hour(260, NIGHT, 0.60f, 30f),
            Hour(340, Color(0xFFFFC2AA), 0.85f, 6f),
            Hour(480, Color(0xFFFFE6B8), 0.60f, 16f),
            Hour(640, Color(0xFFFFFFFF), 0f, 40f),
            Hour(900, Color(0xFFFFFFFF), 0f, 50f),
            Hour(1010, Color(0xFFFFD296), 0.65f, 72f),
            Hour(1075, Color(0xFFFFA36C), 1f, 84f),
            Hour(1130, Color(0xFFD9A0DC), 0.80f, 78f),
            Hour(1220, NIGHT, 0.60f, 60f),
            Hour(1440, NIGHT, 0.60f, 45f)
        )

        /** How far the stars are out at [minutes] after midnight. */
        private fun starsAt(minutes: Int): Float = when {
            minutes < 270 || minutes >= 1190 -> 1f
            minutes < 330 -> (330 - minutes) / 60f
            minutes >= 1130 -> (minutes - 1130) / 60f
            else -> 0f
        }

        /**
         * The light at [minutes] after midnight under a sky that [weatherCode] (WMO) describes, if that is known.
         * Below freezing at [celsius] ice grows on the window, whatever else the weather does.
         */
        fun of(minutes: Int, weatherCode: Int?, celsius: Double? = null): GlassSky {
            val m = minutes.mod(1440)
            val next = HOURS.indexOfFirst { it.minute > m }
            val a = HOURS[next - 1]
            val b = HOURS[next]
            val t = (m - a.minute).toFloat() / (b.minute - a.minute)
            val clear = GlassSky(lerp(a.light, b.light, t), a.strength + (b.strength - a.strength) * t, a.angle + (b.angle - a.angle) * t)
            // Clouds take the color out of the light, and rain makes it gray and cool.
            val freezes = celsius != null && celsius <= 0.0
            return when (weatherCode) {
                null -> clear
                in 51..67, in 80..82, in 95..99 -> GlassSky(lerp(clear.light, Color(0xFFB4C8DC), 0.80f), maxOf(0.70f, clear.strength * 0.8f), clear.angle, rain = true)
                in 71..77, 85, 86 -> GlassSky(lerp(clear.light, Color(0xFFE6F0FF), 0.70f), maxOf(0.55f, clear.strength * 0.8f), clear.angle, snow = true, ice = true)
                3, 45, 48 -> GlassSky(lerp(clear.light, Color(0xFFD5DDE6), 0.60f), maxOf(0.45f, clear.strength * 0.6f), clear.angle, ice = freezes, fog = weatherCode != 3)
                else -> clear.copy(ice = freezes, stars = starsAt(m) * if (weatherCode == 2) 0.6f else 1f)
            }
        }
    }
}

val LocalGlassSky = staticCompositionLocalOf { GlassSky.NONE }

/** The light of this moment. It moves on every ten minutes, so that nothing is painted anew in between. */
@Composable
internal fun rememberGlassSky(weatherCode: Int?, celsius: Double? = null, chosen: WindowWeather = WindowWeather.AUTO): GlassSky {
    if (!isPureStyle()) return GlassSky.NONE
    var minutes by remember { mutableIntStateOf(TripDay.nowMinutes() / 10 * 10) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            minutes = TripDay.nowMinutes() / 10 * 10
        }
    }
    val cold = celsius != null && celsius <= 0.0
    return remember(minutes, weatherCode, cold, chosen) {
        if (chosen == WindowWeather.AUTO) GlassSky.of(minutes, weatherCode, if (cold) 0.0 else null) else GlassSky.of(minutes, chosen.weatherCode)
    }
}

/**
 * The sky over the wallpaper: a wash of its light from the side where it stands, and [drops] on a rainy day, where none run by themselves.
 * By day it is never darker than the wallpaper's darkest color, and by night never brighter than its brightest,
 * so that text stays as readable as [glassPalette] promises.
 */
internal fun CacheDrawScope.skyWash(sky: GlassSky, tokens: LiquidGlassTokens, drops: Boolean = sky.rain): DrawScope.() -> Unit {
    if (sky.strength <= 0.01f || size.width < 2f || size.height < 2f) return { }
    val dark = tokens.isDark
    val color = toLuminance(sky.light, if (tokens.isOled) 0.045f else if (dark) 0.085f else 0.62f)
    val away = sky.angle * 0.017453292f
    // The light enters at the upper left at 45 degrees, further left in the morning and from the right in the evening.
    val from = Offset(size.width * (0.5f - 0.62f * cos(away * 1.6f)), size.height * (0.34f - 0.40f * sin(away)))
    val all = Brush.verticalGradient(*fading(color.copy(alpha = (if (dark) 0.42f else 0.34f) * sky.strength)), endY = size.height)
    val sun = Brush.radialGradient(*fading(color.copy(alpha = (if (dark) 0.72f else 0.62f) * sky.strength)), center = from, radius = size.maxDimension * 0.62f)
    val beads = if (!drops) emptyList() else Random(7).let { r ->
        List(74) { Triple(Offset(r.nextFloat() * size.width, r.nextFloat() * size.height), 1.6f + 4.6f * r.nextFloat() * r.nextFloat(), if (it % 6 == 0) 5f + 9f * r.nextFloat() else 0f) }
    }
    // By day there are none, and on a light wallpaper they could not be seen.
    val stars = if (!dark || sky.stars <= 0.01f) emptyList() else Random(23).let { r ->
        List(110) {
            val far = r.nextFloat()
            Star(Offset(r.nextFloat() * size.width, size.height * 0.78f * far * far), 0.45f + 1.0f * r.nextFloat() * r.nextFloat(), (0.30f + 0.70f * r.nextFloat()) * (1f - 0.75f * far) * sky.stars, TINTS[it % TINTS.size], it % 17 == 0)
        }
    }
    return {
        drawRect(all)
        drawRect(sun)
        stars.forEach { star ->
            val r = star.big.dp.toPx()
            val color = star.tint.copy(alpha = star.shine)
            if (star.bright) {
                drawCircle(Brush.radialGradient(*fading(star.tint.copy(alpha = star.shine * 0.34f)), center = star.at, radius = r * 11f), r * 11f, star.at)
                for (way in RAYS) drawLine(Brush.radialGradient(*fading(color), center = star.at, radius = r * 8f), star.at - way * (r * 8f), star.at + way * (r * 8f), r * 0.55f)
            }
            drawCircle(color, if (star.bright) r * 1.5f else r, star.at)
        }
        val lit = if (dark) 0.34f else 0.85f
        beads.forEach { (at, big, run) ->
            val r = big.dp.toPx()
            // One that runs down leaves its way behind it.
            if (run > 0f) drawRoundRect(
                Brush.verticalGradient(*fading(Color.White.copy(alpha = lit * 0.32f)), startY = at.y, endY = at.y - r * run),
                Offset(at.x - r * 0.55f, at.y - r * run), Size(r * 1.1f, r * run), CornerRadius(r * 0.55f)
            )
            drawCircle(color.copy(alpha = 0.55f), r, at)
            drawCircle(Brush.linearGradient(0f to Color.White.copy(alpha = 0f), 1f to Color.White.copy(alpha = lit * 0.75f), start = at - Offset(r, r), end = at + Offset(r, r)), r, at)
            drawCircle(Color.White.copy(alpha = lit), r * 0.26f, at - Offset(r * 0.36f, r * 0.40f))
        }
    }
}

private class Star(val at: Offset, val big: Float, val shine: Float, val tint: Color, val bright: Boolean)

private val TINTS = listOf(Color.White, Color(0xFFCFE0FF), Color(0xFFFFEBD2), Color(0xFFE6EDFF))
private val RAYS = listOf(Offset(1f, 0f), Offset(0f, 1f))
