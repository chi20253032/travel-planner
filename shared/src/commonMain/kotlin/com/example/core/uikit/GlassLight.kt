package com.example.core.uikit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import androidx.compose.runtime.withFrameNanos

// Light on the glass: it falls from above, so its glint wanders along the rims as the phone is tilted,
// and glass takes only as much color as the place it lies in front of needs for text to be readable.

/** Calls [onTilt] with the part of gravity along the screen's width and height, from -1 to 1. */
@Composable
internal expect fun PhoneTilt(onTilt: (x: Float, y: Float) -> Unit)

/** Where the light falls from in degrees. Read while drawing, so that a tilt only draws the rims anew. */
internal val LocalGlassLight = staticCompositionLocalOf<() -> Float> { { REST_ANGLE } }

/**
 * The same for glass that floats over what is scrolled: there the glint has weight, runs along with a scroll,
 * too far, and back. Cards are on the move themselves, so nobody would see it on them.
 */
internal val LocalFloatingLight = staticCompositionLocalOf<() -> Float> { { REST_ANGLE } }

/** [LocalGlassLight] as slow as water follows it. */
internal val LocalFlowingLight = staticCompositionLocalOf<() -> Float> { { REST_ANGLE } }

private const val REST_ANGLE = 45f

/** How far water still has to go to where the light is already, from -1 to 1: it stands aslant until it gets there. */
internal fun slosh(light: Float, water: Float): Float {
    val behind = (light - water) / 26f
    // What is left of it at the very end is too small to see.
    return (if (behind > 0f) (behind - 0.06f).coerceAtLeast(0f) else (behind + 0.06f).coerceAtMost(0f)).coerceIn(-1f, 1f)
}

/** How far the light has wandered for gravity ([x], [y]); lying flat, a phone has no up and the light rests. */
fun lightAngle(x: Float, y: Float): Float {
    val upright = hypot(x, y).coerceIn(0f, 1f)
    if (upright < 0.12f) return REST_ANGLE
    val roll = atan2(x, y) * 57.29578f
    // Turned half around the rim looks the same again, so nothing jumps where the angle does.
    return REST_ANGLE + roll.coerceIn(-90f, 90f) * ((upright - 0.12f) / 0.5f).coerceIn(0f, 1f)
}

@Composable
internal fun rememberGlassLight(): Pair<() -> Float, () -> Float> {
    val slow = remember { mutableFloatStateOf(REST_ANGLE) }
    val water = remember { floatArrayOf(REST_ANGLE, 0f) }
    val scope = rememberCoroutineScope()
    val angle = remember { mutableFloatStateOf(REST_ANGLE) }
    val smooth = remember { floatArrayOf(REST_ANGLE) }
    PhoneTilt { x, y ->
        smooth[0] += (lightAngle(x, y) - smooth[0]) * 0.18f
        // Steps too small to see are not worth a new picture.
        if (abs(smooth[0] - angle.floatValue) >= 0.75f) angle.floatValue = smooth[0]
        // Water has weight: it runs past the place it wants to go to, and swings back.
        if (scope.moves()) {
            water[1] = water[1] * 0.90f + (smooth[0] - water[0]) * 0.022f
            water[0] += water[1]
        }
        if (abs(water[0] - slow.floatValue) >= 0.75f) slow.floatValue = water[0]
    }
    return remember { Pair({ angle.floatValue }, { slow.floatValue }) }
}

/** [picture] in ordinary memory: Android keeps pictures of the screen where only its graphics chip can draw them. */
internal expect fun readable(picture: ImageBitmap): ImageBitmap

/**
 * What this layer shows, or null where the graphics chip cannot give it. Android then hands over a picture
 * around nothing, which only fails when it is looked at.
 */
internal suspend fun GraphicsLayer.pictureOrNull(): ImageBitmap? = try {
    toImageBitmap().takeIf { it.width > 0 && it.height > 0 }
} catch (stopped: CancellationException) {
    throw stopped
} catch (_: Exception) {
    null
}

/** How light the wallpaper is, place by place. */
@Stable
class WallpaperLight {
    var cells by mutableStateOf<FloatArray?>(null)
    var place: LayoutCoordinates? = null

    /** The darkest and the brightest of the wallpaper behind [glass], or null while that is not known. */
    internal fun behind(glass: LayoutCoordinates?): ClosedFloatingPointRange<Float>? {
        val map = cells ?: return null
        val stage = place?.takeIf { it.isAttached } ?: return null
        val here = glass?.takeIf { it.isAttached } ?: return null
        val at = runCatching { stage.localBoundingBoxOf(here, clipBounds = false) }.getOrNull() ?: return null
        return range(map, at, Size(stage.size.width.toFloat(), stage.size.height.toFloat()))
    }

    companion object {
        const val COLUMNS = 18
        const val ROWS = 40

        fun range(map: FloatArray, at: Rect, whole: Size): ClosedFloatingPointRange<Float>? {
            if (whole.width <= 0f || whole.height <= 0f) return null
            val left = (at.left / whole.width * COLUMNS).toInt().coerceIn(0, COLUMNS - 1)
            val right = (at.right / whole.width * COLUMNS).toInt().coerceIn(left, COLUMNS - 1)
            val top = (at.top / whole.height * ROWS).toInt().coerceIn(0, ROWS - 1)
            val bottom = (at.bottom / whole.height * ROWS).toInt().coerceIn(top, ROWS - 1)
            var low = 1f
            var high = 0f
            for (y in top..bottom) for (x in left..right) {
                val l = map[y * COLUMNS + x]
                if (l < low) low = l
                if (l > high) high = l
            }
            return low..high
        }

        /** The luminance of every cell of [picture]. */
        fun measure(picture: ImageBitmap): FloatArray {
            var from = readable(picture)
            // Halving again and again lets every pixel count, which one big step would not.
            while (from.width > COLUMNS * 4 && from.height > ROWS * 4) from = scaled(from, from.width / 2, from.height / 2)
            val small = scaled(from, COLUMNS, ROWS)
            val pixels = IntArray(COLUMNS * ROWS)
            small.readPixels(pixels)
            return FloatArray(pixels.size) { Color(pixels[it]).luminance() }
        }

        private fun scaled(from: ImageBitmap, width: Int, height: Int): ImageBitmap {
            val to = ImageBitmap(width, height)
            Canvas(to).drawImageRect(from, IntOffset.Zero, IntSize(from.width, from.height), IntOffset.Zero, IntSize(width, height), Paint().apply { filterQuality = FilterQuality.Medium })
            return to
        }
    }
}

internal val LocalWallpaperLight = staticCompositionLocalOf<WallpaperLight?> { null }

private var measured: Pair<Any, FloatArray>? = null

/** Measures [stage] when it is first drawn and whenever [key] changes; a photo may take a moment to load. */
@Composable
internal fun rememberWallpaperLight(stage: StageLayer, key: Any?, slowToLoad: Boolean): WallpaperLight {
    val light = remember(stage) { WallpaperLight() }
    LaunchedEffect(stage, key, stage.place?.size, stage.drawn) {
        if (!stage.drawn) return@LaunchedEffect
        val size = stage.place?.size ?: return@LaunchedEffect
        if (size.width < 8 || size.height < 8) return@LaunchedEffect
        light.place = stage.place
        // The drawn wallpaper is the same on the next screen that lies on it, so it is measured only once.
        val wallpaper = Triple(key, size.width, size.height)
        measured?.takeIf { !slowToLoad && it.first == wallpaper }?.let {
            light.cells = it.second
            return@LaunchedEffect
        }
        for (wait in if (slowToLoad) listOf(3, 30, 90, 240) else listOf(3)) {
            // Counted in frames, because the picture may only be read between two of them.
            repeat(wait) { withFrameNanos { } }
            val picture = stage.graphicsLayer.pictureOrNull() ?: continue
            // Without a measurement glass is only tinted for the worst case; that must never stop the app.
            if (picture.width >= 8 && picture.height >= 8) runCatching {
                // Every pixel counts, which is too much to do between two frames.
                withContext(Dispatchers.Default) { WallpaperLight.measure(picture) }
            }.onSuccess {
                light.cells = it
                if (!slowToLoad) measured = wallpaper to it
            }
        }
    }
    return light
}
