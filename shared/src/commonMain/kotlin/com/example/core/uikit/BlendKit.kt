package com.example.core.uikit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.core.designsystem.LiquidGlassTokens
import com.example.core.designsystem.LocalLiquidGlassTokens
import com.example.core.designsystem.LocalUiStyle
import com.example.core.platform.PlatformPhotoImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Material and the app's own style together. Each has its part: shapes, type, spacing and motion are
 * Material's, while the flowing color, the shining edge and the floating bars are the app's own, and only
 * what matters most on a screen gets them.
 */

/** True inside what matters most on the screen: only there does a mix with Material let its color flow. */
internal val LocalInHero = staticCompositionLocalOf { false }

/** Whether a main action has the app's flowing gradient here. In a mix with Material, one place stands out and the rest stays calm. */
@Composable
internal fun colorFlows(): Boolean {
    val style = LocalUiStyle.current
    return style.original && (!style.m3e || LocalInHero.current || LocalDialogActions.current)
}

/** For a card that is highlighted everywhere but in the mix, where the highlight belongs to the one main card. */
@Composable
fun secondaryGlow(): Boolean = !LocalUiStyle.current.blend

/** What was pressed last, for what opens to grow out of it. */
@Stable
internal class PressedPlace {
    private var at: LayoutCoordinates? = null
    private var bounds: Rect? = null

    fun press(place: LayoutCoordinates?) {
        at = place
    }

    /** Where it lies inside [origin], or null if it is gone or [touch] is not on it. */
    fun on(origin: LayoutCoordinates?, touch: Offset?): Rect? {
        val place = at?.takeIf { it.isAttached } ?: return null
        val rect = origin?.takeIf { it.isAttached }?.localBoundingBoxOf(place, clipBounds = false) ?: return null
        return rect.takeIf { touch != null && it.inflate(4f).contains(touch) && it.width > 1f && it.height > 1f }
    }
}

/** Remembers itself as what was pressed when a finger comes down on it. */
internal fun Modifier.growsInto(): Modifier = composed {
    val host = LocalOverlayHost.current ?: return@composed this
    val own = remember { arrayOfNulls<LayoutCoordinates>(1) }
    onGloballyPositioned { own[0] = it }.pointerInput(host) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            host.pressed.press(own[0])
        }
    }
}

/** A dialog opening out of the card that was pressed, and closing back into it: Material's container transform. */
@Stable
internal class CardGrowth(private val from: Rect?, private val part: Animatable<Float, AnimationVector1D>, private val origin: () -> LayoutCoordinates?) {
    private var full by mutableStateOf(Rect.Zero)
    val placed: (LayoutCoordinates) -> Unit = { place -> origin()?.takeIf { it.isAttached }?.let { full = it.localBoundingBoxOf(place, clipBounds = false) } }

    private fun start(): Rect = from ?: full.center.let { Rect(it, full.width * 0.43f) }

    /** How large the dialog is drawn: at first as wide as the card it comes from. */
    private fun size(t: Float): Float = lerp((start().width / full.width.coerceAtLeast(1f)).coerceIn(0.24f, 1f), 1f, t)

    /** What of the dialog can be seen, in its own measure. */
    private fun window(t: Float, whole: Size, corner: Float): RoundRect {
        val s = size(t)
        val w = lerp((start().width / s).coerceAtMost(whole.width), whole.width, t.coerceAtMost(1f))
        val h = lerp((start().height / s).coerceAtMost(whole.height), whole.height, t.coerceAtMost(1f))
        return RoundRect(Rect((whole.width - w) / 2f, 0f, (whole.width + w) / 2f, h), CornerRadius(corner / s))
    }

    private fun moved(t: Float): Offset = (start().topCenter - full.topCenter) * (1f - t)

    private val seen = object : Shape {
        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
            Outline.Rounded(window(part.value, size, with(density) { 28.dp.toPx() }))
    }

    val opening: GraphicsLayerScope.() -> Unit = {
        val t = part.value
        if (full.width > 1f) {
            transformOrigin = TransformOrigin(0.5f, 0f)
            scaleX = size(t); scaleY = scaleX
            moved(t).let { translationX = it.x; translationY = it.y }
            alpha = (t * 5f).coerceIn(0f, 1f)
            // At rest the dialog keeps the shadow that a clip would cut off.
            if (part.isRunning || t < 0.999f) { clip = true; shape = seen }
        } else alpha = 0f
    }

    /** What the dialog showed, while it goes back to where it came from. */
    @Composable
    fun Closing(picture: ImageBitmap?) {
        val path = remember { Path() }
        if (picture != null) Canvas(Modifier.fillMaxSize()) {
            val t = part.value
            if (full.width <= 1f) return@Canvas
            path.rewind()
            path.addRoundRect(window(t, full.size, 28.dp.toPx()))
            withTransform({
                moved(t).let { translate(it.x + full.left, it.y + full.top) }
                scale(size(t), size(t), Offset(full.width / 2f, 0f))
            }) {
                clipPath(path) { drawImage(picture, Offset(-full.left, -full.top), alpha = (t * 3.2f).coerceIn(0f, 1f)) }
            }
        }
    }
}

/** The strongest hue of [pixels] in a full color, or null where they are nearly gray. */
internal fun leadingColor(pixels: List<Color>): Color? {
    // Twelve kinds of hue; the one with the most color in it wins, and is averaged.
    val weight = FloatArray(12); val r = FloatArray(12); val g = FloatArray(12); val b = FloatArray(12)
    for (c in pixels) {
        val high = maxOf(c.red, c.green, c.blue); val low = minOf(c.red, c.green, c.blue); val span = high - low
        if (span < 0.10f || high < 0.16f) continue
        val hue = when (high) { c.red -> (c.green - c.blue) / span; c.green -> 2f + (c.blue - c.red) / span; else -> 4f + (c.red - c.green) / span }
        val kind = (hue.mod(6f) * 2f).toInt().coerceIn(0, 11)
        weight[kind] += span; r[kind] += c.red * span; g[kind] += c.green * span; b[kind] += c.blue * span
    }
    val best = weight.indices.maxBy { weight[it] }
    if (weight[best] < pixels.size * 0.02f) return null
    return Color((r[best] / weight[best]).coerceIn(0f, 1f), (g[best] / weight[best]).coerceIn(0f, 1f), (b[best] / weight[best]).coerceIn(0f, 1f))
}

/** [color], as light or dark as [like], so that it can stand in for it. */
internal fun toneOf(color: Color, like: Color): Color {
    val goal = like.luminance()
    val toward = if (color.luminance() < goal) Color.White else Color.Black
    var low = 0f; var high = 1f
    repeat(12) {
        val mid = (low + high) / 2f
        if ((lerp(color, toward, mid).luminance() < goal) == (toward == Color.White)) low = mid else high = mid
    }
    return lerp(color, toward, high).copy(alpha = like.alpha)
}

internal fun LiquidGlassTokens.tintedBy(photo: Color?): LiquidGlassTokens = if (photo == null) this else copy(
    auroraColors = auroraColors.mapIndexed { i, c -> if (i == 1 || i == 2) lerp(c, toneOf(photo, c), if (i == 1) 0.55f else 0.8f) else c },
    accentGradient = accentGradient.mapIndexed { i, c -> if (i == accentGradient.lastIndex && i > 0) toneOf(photo, c) else c }
)

/** Lets the colors that flow through the mix take up the leading color of the newest photo of the trip. */
@Composable
internal fun PhotoColors(content: @Composable () -> Unit) {
    val picture = LocalGlassPicture.current
    var found by remember(picture) { mutableStateOf<Color?>(null) }
    val layer = rememberGraphicsLayer()
    if (picture != null && found == null) {
        Box(Modifier.size(24.dp).clearAndSetSemantics { }.drawWithContent { layer.record { this@drawWithContent.drawContent() } }) {
            PlatformPhotoImage(picture, null, Modifier.fillMaxSize())
        }
        LaunchedEffect(picture) {
            // Some pictures come from far away.
            for (wait in longArrayOf(300, 700, 1_500, 4_000, 10_000)) {
                delay(wait)
                val map = layer.pictureOrNull()?.toPixelMap() ?: continue
                found = leadingColor((0 until map.height).flatMap { y -> (0 until map.width).map { x -> map[x, y] } })
                if (found != null) break
            }
        }
    }
    val tokens = LocalLiquidGlassTokens.current
    val rest = tokens.accentGradient.lastOrNull() ?: MaterialTheme.colorScheme.tertiary
    // It comes in gently, and then stands still.
    val color by animateColorAsState(found ?: rest, MaterialTheme.motionScheme.slowEffectsSpec(), label = "photo_color")
    CompositionLocalProvider(LocalLiquidGlassTokens provides if (found == null) tokens else remember(tokens, color) { tokens.tintedBy(color) }, content = content)
}

/** The round mark behind the chosen tab: its front edge runs ahead of the other, as on Material's own bars. */
@Composable
internal fun Modifier.slidingMark(chosen: Any, target: () -> Rect, color: Color): Modifier {
    val fast = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val slow = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val front = remember { Animatable(1f) }
    val back = remember { Animatable(1f) }
    // Where it left from; the place it goes to may still be growing meanwhile.
    val from = remember { arrayOf(Rect.Zero) }
    val shown = remember { arrayOf(Rect.Zero) }
    val before = remember { arrayOf(chosen) }
    if (before[0] != chosen) {
        before[0] = chosen
        from[0] = shown[0]
    }
    LaunchedEffect(chosen) {
        if (from[0].width <= 1f) return@LaunchedEffect
        front.snapTo(0f)
        back.snapTo(0f)
        launch { front.animateTo(1f, fast) }
        back.animateTo(1f, slow)
    }
    return drawWithContent {
        val to = target()
        if (to.width > 1f) {
            val start = from[0].takeIf { it.width > 1f } ?: to
            val rightward = to.center.x >= start.center.x
            val left = lerp(start.left, to.left, if (rightward) back.value else front.value)
            val right = lerp(start.right, to.right, if (rightward) front.value else back.value)
            shown[0] = Rect(left, to.top, right.coerceAtLeast(left + to.height * 0.5f), to.bottom)
            drawRoundRect(color, shown[0].topLeft, shown[0].size, CornerRadius(to.height / 2f))
        }
        drawContent()
    }
}
